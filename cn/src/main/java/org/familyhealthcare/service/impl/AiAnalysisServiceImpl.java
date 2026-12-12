package org.familyhealthcare.service.impl;

import org.familyhealthcare.entity.*;
import org.familyhealthcare.mapper.*;
import org.familyhealthcare.service.*;
import org.familyhealthcare.util.CurrentUserUtil;
import org.familyhealthcare.util.DataScopeHelper;
import org.familyhealthcare.vo.AiAnalysisResultVO;
import org.familyhealthcare.vo.DialysisStatsVO;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import static org.familyhealthcare.util.ExportLocalization.text;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.time.LocalDate;

/**
 * AI analysisserviceimplement
 */
@Service
public class AiAnalysisServiceImpl implements AiAnalysisService {
    @Autowired private org.familyhealthcare.service.medicationexecution.MedicationTrackingGuard medicationTracking;

    @Value("${deepseek.api.key:}")
    private String apiKey;

    @Value("${deepseek.api.url:}")
    private String apiUrl;

    @Value("${deepseek.api.model:deepseek-chat}")
    private String apiModel;

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("aiAnalysisRestTemplate")
    private RestTemplate restTemplate;

    @Autowired
    private DialysisRecordService dialysisRecordService;

    @Autowired
    private DryWeightMonthlyService dryWeightMonthlyService;

    @Autowired
    private AiAnalysisRecordMapper aiAnalysisRecordMapper;

    @Autowired
    private DataScopeHelper dataScopeHelper;

    @Autowired
    private PatientClinicalService patientClinicalService;

    @Autowired
    private ComplicationRecordService complicationRecordService;

    @Autowired
    private MedicationService medicationService;

    @Autowired private BpSelfMonitorRecordMapper bpSelfMonitorRecordMapper;
    @Autowired private MedicationIntakeMapper medicationIntakeMapper;
    @Autowired private NutritionDiaryMapper nutritionDiaryMapper;
    @Autowired private ComplicationRecordMapper complicationRecordMapper;

    @Override
    public AiAnalysisResultVO analyzeDialysisData(String timeType, String timeValue, Long patientId) {
        if (patientId == null) {
            throw new IllegalStateException("Select a patient");
        }
        DialysisStatsVO stats = dialysisRecordService.getStatistics(timeType, timeValue, patientId);
        DialysisStatsVO chartData = dialysisRecordService.getChartData(timeType, timeValue, patientId);
        List<DryWeightMonthly> dryWeightList = dryWeightMonthlyService.listAllOrderByMonth(patientId);

        String prompt = buildPrompt(stats, chartData, dryWeightList, timeType, timeValue, patientId);
        String rawResult = callDeepSeek(prompt);

        AiAnalysisResultVO vo = new AiAnalysisResultVO();
        vo.setRawText(rawResult);
        vo.setPeriodLabel(formatPeriod(timeType, timeValue));

        // populateindicatorsnapshot
        vo.setTotalCount(stats.getTotalCount() != null ? stats.getTotalCount().intValue() : 0);
        vo.setAvgOnWeight(stats.getAvgOnWeight());
        vo.setAvgOffWeight(stats.getAvgOffWeight());
        vo.setAvgWeightGain(stats.getAvgWeightGain());
        vo.setAvgUfAmount(stats.getAvgUfAmount());
        vo.setDehydrationMatchRate(stats.getDehydrationMatchRate());

        // parseDry Weightadjustment conclusion
        parseConclusion(rawResult, vo);

        return vo;
    }

    @Override
    public String analyzeHealthSnapshot(Long patientId, int rangeDays, Collection<String> analysisItems) {
        Patient patient = dataScopeHelper.requirePatient(patientId);
        int days = Math.max(1, Math.min(rangeDays, 365));
        Set<String> items = analysisItems == null ? Collections.emptySet() : analysisItems.stream()
                .filter(Objects::nonNull).map(String::trim).map(String::toUpperCase).collect(Collectors.toCollection(LinkedHashSet::new));
        if (items.isEmpty()) items.addAll(Arrays.asList("DIALYSIS", "VITALS", "MEDICATION", "NUTRITION", "COMPLICATION"));
        LocalDate from = LocalDate.now().minusDays(days - 1L);
        StringBuilder prompt = new StringBuilder();
        prompt.append(text("Analyze the supplied family-health records. Do not diagnose or independently change prescriptions.\n",
                        "请分析以下家庭健康记录，不作诊断，也不自行更改处方。\n"))
                .append(text("Patient: ", "患者：")).append(patient == null ? text("Unknown", "未知") : patient.getName())
                .append(text("; Review period: last ", "；分析期间：最近 ")).append(days).append(text(" days, from ", " 天，开始于 "))
                .append(from).append(".\n")
                .append(text("Analyze only recorded data. State what is missing and do not invent information.\n\n", "仅分析已有数据，明确说明缺失信息，不得编造。\n\n"));
        if (items.contains("DIALYSIS")) {
            List<DialysisRecord> rows = dialysisRecordService.list(new QueryWrapper<DialysisRecord>().eq("patient_id", patientId).ge("record_date", from).orderByDesc("record_date").last("limit 60"));
            prompt.append("【透析与体重】\n").append(JSON.toJSONString(rows)).append("\n");
        }
        if (items.contains("VITALS")) {
            List<BpSelfMonitorRecord> rows = bpSelfMonitorRecordMapper.selectList(new QueryWrapper<BpSelfMonitorRecord>().eq("patient_id", patientId).ge("record_date", from).orderByDesc("record_date").orderByDesc("record_time").last("limit 100"));
            prompt.append("【血压与血糖】\n").append(JSON.toJSONString(rows.stream().map(this::legacyVitalsFields).collect(Collectors.toList()))).append("\n");
        }
        if (items.contains("MEDICATION")) {
            List<Medication> meds = medicationService.listActiveMedications(patientId);
            List<MedicationIntake> intakes = medicationIntakeMapper.selectList(new QueryWrapper<MedicationIntake>().eq("patient_id", patientId).ge("scheduled_at", from.atStartOfDay()).orderByDesc("scheduled_at").last("limit 100"));
            org.familyhealthcare.service.medicationexecution.MedicationTrackingGuard.LegacyRead legacy=medicationTracking.legacyRead(patientId);
            List<Map<String,Object>> medicationFields=new ArrayList<>(),intakeFields=new ArrayList<>();
            // 白名单保留旧字段；新增实体属性永远不会自动进入外部模型请求。
            for(Medication m:legacy.untrackedMedications(meds))medicationFields.add(legacyMedicationFields(m));
            for(MedicationIntake i:legacy.untrackedIntakes(intakes))intakeFields.add(legacyIntakeFields(i));
            prompt.append("【当前用药】\n").append(JSON.toJSONString(medicationFields)).append("\n【用药执行情况】\n").append(JSON.toJSONString(intakeFields)).append("\n")
                    .append(text("Collaborative medication execution and stock records are outside this analysis. Missing records do not establish adherence, completion or safety.\n", "协作用药执行及库存记录不在本分析范围内。缺少记录不代表依从、完成或安全。\n"));
        }
        if (items.contains("NUTRITION")) {
            List<NutritionDiary> rows = nutritionDiaryMapper.selectList(new QueryWrapper<NutritionDiary>().eq("patient_id", patientId).ge("record_date", from).orderByDesc("record_date").last("limit 60"));
            prompt.append("【营养与液体摄入】\n").append(JSON.toJSONString(rows)).append("\n");
        }
        if (items.contains("COMPLICATION")) {
            List<ComplicationRecord> rows = complicationRecordMapper.selectList(new QueryWrapper<ComplicationRecord>().eq("patient_id", patientId).ge("occurrence_date", from).orderByDesc("occurrence_date").last("limit 60"));
            prompt.append("【并发症与不适】\n").append(JSON.toJSONString(rows)).append("\n");
        }
        prompt.append(text("\nUse these sections in no more than 800 words: 1. Overall condition; 2. Changes needing attention, ordered by urgency; 3. Family-care tasks; 4. Measurements or follow-up to discuss. Identify urgent warning signs clearly. End by explaining that this summary supports record review and does not replace professional diagnosis.\n",
                "\n请按以下结构作答，总字数不超过 800 字：1. 总体情况；2. 需要关注的变化，按紧急程度排序；3. 家庭照护事项；4. 需要讨论的复测或复诊安排。明确指出紧急警示信号，并在末尾说明本分析仅供记录复核，不能代替专业诊断。\n"));
        return callDeepSeek(prompt.toString(), false);
    }

    /** 只保留既有十七个字段，新增原始事实或未来实体字段不能自动进入外部模型。 */
    private Map<String,Object> legacyVitalsFields(BpSelfMonitorRecord row) {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("patientId", row.getPatientId());
        out.put("userId", row.getUserId());
        out.put("recordDate", row.getRecordDate());
        out.put("recordTime", row.getRecordTime());
        out.put("measureType", row.getMeasureType());
        out.put("systolicBp", row.getSystolicBp());
        out.put("diastolicBp", row.getDiastolicBp());
        out.put("bloodGlucose", row.getBloodGlucose());
        out.put("bgUnit", row.getBgUnit());
        out.put("measurePeriod", row.getMeasurePeriod());
        out.put("sourceType", row.getSourceType());
        out.put("sourceExternalId", row.getSourceExternalId());
        out.put("verificationStatus", row.getVerificationStatus());
        out.put("remark", row.getRemark());
        // 保留原实体 JsonFormat 的秒精度编码，不能让 Map 序列化额外暴露纳秒。
        out.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        out.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return out;
    }

    private Map<String,Object> legacyMedicationFields(Medication m) {
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("drugName",m.getDrugName());out.put("genericName",m.getGenericName());out.put("specification",m.getSpecification());out.put("unit",m.getUnit());out.put("dosageForm",m.getDosageForm());out.put("manufacturer",m.getManufacturer());out.put("approvalNumber",m.getApprovalNumber());out.put("category",m.getCategory());out.put("defaultDosage",m.getDefaultDosage());out.put("remark",m.getRemark());out.put("isActive",m.getIsActive());return out;
    }
    private Map<String,Object> legacyIntakeFields(MedicationIntake i) {
        Map<String,Object> out=new LinkedHashMap<>();out.put("scheduledAt",i.getScheduledAt());out.put("status",i.getStatus());out.put("actionAt",i.getActionAt());out.put("snoozeUntil",i.getSnoozeUntil());out.put("dosage",i.getDosage());out.put("reason",i.getReason());return out;
    }

    @Override
    public boolean saveAnalysis(AiAnalysisRecord record) {
        Long userId = CurrentUserUtil.getCurrentUserId();
        if (record.getPatientId() == null) {
            throw new IllegalStateException("Select a patient");
        }
        dataScopeHelper.requirePatientAccess(record.getPatientId(), null, true);
        record.setUserId(userId);
        return aiAnalysisRecordMapper.insert(record) > 0;
    }

    @Override
    public List<AiAnalysisRecord> listHistory(String timeType, String timeValue, Long patientId) {
        if (patientId == null) {
            return java.util.Collections.emptyList();
        }
        Long userId = CurrentUserUtil.getCurrentUserId();
        QueryWrapper<AiAnalysisRecord> qw = new QueryWrapper<>();
        if (!CurrentUserUtil.isAdmin()) {
            dataScopeHelper.applyUserScope(qw);
        }
        qw.eq("patient_id", patientId);
        qw.orderByDesc("created_at");
        if (timeType != null && !timeType.isEmpty()) {
            qw.eq("time_type", timeType);
        }
        if (timeValue != null && !timeValue.isEmpty()) {
            qw.eq("time_value", timeValue);
        }
        return aiAnalysisRecordMapper.selectList(qw);
    }

    @Override
    public boolean deleteAnalysis(Long id) {
        AiAnalysisRecord existing = aiAnalysisRecordMapper.selectById(id);
        if (existing == null) {
            return false;
        }
        dataScopeHelper.requirePatientOrOwner(existing.getPatientId(), existing.getUserId());
        return aiAnalysisRecordMapper.deleteById(id) > 0;
    }

    /**
     * parseAIBacktextin Dry Weightadjustment conclusion
     */
    private void parseConclusion(String text, AiAnalysisResultVO vo) {
        if (text == null) return;

        // trymatchJSONblock
        Pattern jsonPattern = Pattern.compile("```json\\s*([\\s\\S]*?)\\s*```");
        Matcher jsonMatcher = jsonPattern.matcher(text);
        if (jsonMatcher.find()) {
            try {
                JSONObject json = JSON.parseObject(jsonMatcher.group(1));
                vo.setDwAdjustNeeded(normalizeAdjustment(analysisValue(json, "YesNoadjustment needed", "是否需要调整")));
                vo.setDwAdjustAmount(parseDecimal(analysisValue(json, "recommendationadjustment amount", "建议调整量")));
                vo.setDwTargetWeight(parseDecimal(analysisValue(json, "recommendationtargetDry Weight", "建议目标干体重")));
                vo.setDwAdjustReason(analysisValue(json, "adjustment rationale", "调整理由"));
                // multipledimensionassessment
                vo.setWeightControlEval(analysisValue(json, "Weightcontrol assessment", "体重控制评估"));
                vo.setDehydrationEval(analysisValue(json, "fluid removal assessment", "液体清除评估"));
                vo.setBpControlEval(analysisValue(json, "Blood Pressurecontrol assessment", "血压控制评估"));
                vo.setMainRisk(analysisValue(json, "primaryRiskNotice", "主要风险提示"));
                vo.setDietAdvice(analysisValue(json, "dietrecommendation", "饮食建议"));
                vo.setFluidAdvice(analysisValue(json, "fluid intake controlrecommendation", "液体摄入控制建议"));
                vo.setExerciseAdvice(analysisValue(json, "exerciserecommendation", "运动建议"));
                vo.setMedicationAdvice(analysisValue(json, "medicationrecommendation", "用药建议"));
                vo.setFollowUpAdvice(analysisValue(json, "follow-upfollow-up examinationrecommendation", "复诊复查建议"));
                // enhancefield
                vo.setComplicationRiskAssessment(analysisValue(json, "complicationRiskassessment", "并发症风险评估"));
                vo.setMedicationAdviceDetails(analysisValue(json, "medicationDetailedrecommendation", "详细用药建议"));
                vo.setVitalSignTrendSummary(analysisValue(json, "Blood Pressuretrend summary", "血压趋势摘要"));
                return;
            } catch (Exception ignored) {
            }
        }

        // exitreturnto positivethenmatchtextrow
        Pattern needPattern = Pattern.compile("(?:YesNoadjustment needed|Adjustment needed|是否需要调整)[:：]\\s*(.+?)(?:\\n|$)");
        Pattern amountPattern = Pattern.compile("(?:recommendationadjustment amount|Suggested adjustment|建议调整量)[:：]\\s*([+\\-]?\\d+\\.?\\d*)\\s*kg");
        Pattern targetPattern = Pattern.compile("(?:recommendationtargetDry Weight|Suggested target dry weight|建议目标干体重)[:：]\\s*(\\d+\\.?\\d*)\\s*kg");
        Pattern reasonPattern = Pattern.compile("(?:adjustment rationale|Rationale|调整理由)[:：]\\s*(.+?)(?:\\n|$)");

        Matcher m1 = needPattern.matcher(text);
        if (m1.find()) vo.setDwAdjustNeeded(normalizeAdjustment(m1.group(1).trim()));

        Matcher m2 = amountPattern.matcher(text);
        if (m2.find()) vo.setDwAdjustAmount(new BigDecimal(m2.group(1)));

        Matcher m3 = targetPattern.matcher(text);
        if (m3.find()) vo.setDwTargetWeight(new BigDecimal(m3.group(1)));

        Matcher m4 = reasonPattern.matcher(text);
        if (m4.find()) vo.setDwAdjustReason(m4.group(1).trim());
    }

    private String analysisValue(JSONObject json, String englishKey, String chineseKey) {
        String value = json.getString(englishKey);
        return value != null ? value : json.getString(chineseKey);
    }

    private String normalizeAdjustment(String value) {
        if (value == null) return null;
        if ("Yes".equalsIgnoreCase(value.trim()) || "是".equals(value.trim())) return "Yes";
        if ("No".equalsIgnoreCase(value.trim()) || "否".equals(value.trim())) return "No";
        return value;
    }

    private BigDecimal parseDecimal(String val) {
        if (val == null || val.trim().isEmpty()) return null;
        try {
            String clean = val.replace("kg", "").replace("+", "").trim();
            return new BigDecimal(clean);
        } catch (Exception e) {
            return null;
        }
    }

    private String buildPrompt(DialysisStatsVO stats, DialysisStatsVO chartData,
                               List<DryWeightMonthly> dryWeightList,
                               String timeType, String timeValue, Long patientId) {
        StringBuilder sb = new StringBuilder();
        String period = formatPeriod(timeType, timeValue);

        // getenhancedata
        PatientClinical clinical = patientClinicalService.getByPatientId(patientId);
        List<ComplicationRecord> recentComplications = complicationRecordService.listByPatient(patientId);
        List<Medication> activeMedications = medicationService.listActiveMedications(patientId);

        sb.append("你是一名专业的肾内科透析治疗临床助手，请根据以下患者透析数据提供专业分析和建议。\n\n");
        sb.append("【分析周期】").append(period).append("\n\n");

        sb.append("【统计数据】\n");
        sb.append("- 记录总数：").append(stats.getTotalCount()).append(" 次\n");
        sb.append("- 平均透前体重：").append(fmt(stats.getAvgOnWeight())).append(" kg\n");
        sb.append("- 平均透后体重：").append(fmt(stats.getAvgOffWeight())).append(" kg\n");
        sb.append("- 平均透析间期体重增长：").append(fmt(stats.getAvgWeightGain())).append(" kg\n");
        sb.append("- 平均超滤量：").append(fmt(stats.getAvgUfAmount())).append(" kg\n");
        sb.append("- 日均体重增长：").append(fmt(stats.getAvgDailyWeightGain())).append(" kg/天\n");
        sb.append("- 超滤达标率：").append(fmt(stats.getDehydrationMatchRate())).append("%\n");
        sb.append("- 超滤过量：").append(fmt(stats.getDehydrationMatchRate() == null ? null : stats.getTooMuchCount())).append(" 次\n");
        sb.append("- 超滤不足：").append(fmt(stats.getDehydrationMatchRate() == null ? null : stats.getInsufficientCount())).append(" 次\n");
        sb.append("- 超滤达标：").append(fmt(stats.getDehydrationMatchRate() == null ? null : stats.getMatchCount())).append(" 次\n");
        sb.append("- 体重增长达标（干体重的 3%～5%）：").append(fmt(stats.getIdealGainCount())).append(" 次\n");
        sb.append("- 体重增长低于干体重的 3%：").append(fmt(stats.getUnder3pctCount())).append(" 次\n");
        sb.append("- 体重增长超过干体重的 5%：").append(fmt(stats.getOver5pctCount())).append(" 次\n");
        sb.append("- 平均收缩压：").append(fmt(stats.getAvgSystolicBp())).append(" mmHg\n");
        sb.append("- 平均舒张压：").append(fmt(stats.getAvgDiastolicBp())).append(" mmHg\n");
        sb.append("- 血压异常：").append(fmt(stats.getBpAbnormalCount())).append(" 次\n");
        sb.append("- 收缩压异常：").append(fmt(stats.getBpSysAbnormalCount())).append(" 次\n");
        sb.append("- 舒张压异常：").append(fmt(stats.getBpDiaAbnormalCount())).append(" 次\n");

        appendDryWeightSection(sb, dryWeightList, timeType, timeValue);
        appendOffVsDrySection(sb, chartData);

        // enhancedata: Patientclinicalinformation
        if (clinical != null) {
            sb.append("\n【患者临床信息】\n");
            sb.append("- 透析类型：").append(clinical.getDialysisType() != null ? clinical.getDialysisType() : "未录入").append("\n");
            sb.append("- 开始透析日期：").append(clinical.getDialysisStartDate() != null ? clinical.getDialysisStartDate().toString() : "未录入").append("\n");
            sb.append("- 血管通路：").append(clinical.getVascularAccess() != null ? clinical.getVascularAccess() : "未录入").append("\n");
            sb.append("- 原发诊断：").append(clinical.getPrimaryDiagnosis() != null ? clinical.getPrimaryDiagnosis() : "未录入").append("\n");
            sb.append("- 药物过敏：").append(clinical.getAllergyDrugs() != null ? clinical.getAllergyDrugs() : "无").append("\n");
            if (clinical.getTargetDryWeight() != null) sb.append("- 目标干体重：").append(fmt(clinical.getTargetDryWeight())).append(" kg\n");
            if (clinical.getFluidLimitMl() != null) sb.append("- 每日液体上限：").append(clinical.getFluidLimitMl()).append(" ml\n");
        }

        // enhancedata: complicationhistory
        if (recentComplications != null && !recentComplications.isEmpty()) {
            sb.append("\n【并发症历史】\n");
            int limit = Math.min(recentComplications.size(), 5);
            for (int i = 0; i < limit; i++) {
                ComplicationRecord c = recentComplications.get(i);
                sb.append("- ").append(c.getOccurrenceDate() != null ? c.getOccurrenceDate().toString() : "")
                        .append(" ").append(c.getComplicationType() != null ? c.getComplicationType() : "")
                        .append("(").append(c.getSeverity() != null ? c.getSeverity() : "").append(")")
                        .append(": ").append(c.getDescription() != null ? c.getDescription() : "").append("\n");
            }
        }

        // enhancedata: currentmedication regimen
        if (activeMedications != null && !activeMedications.isEmpty()) {
            sb.append("\n【当前用药方案】\n");
            for (Medication med : activeMedications) {
                sb.append("- ").append(med.getDrugName() != null ? med.getDrugName() : "");
                if (med.getGenericName() != null) sb.append("(").append(med.getGenericName()).append(")");
                if (med.getDefaultDosage() != null) sb.append(" ").append(med.getDefaultDosage());
                if (med.getDosageForm() != null) sb.append(" [").append(med.getDosageForm()).append("]");
                sb.append("\n");
            }
        }

        if (stats.getMonthlyStats() != null && !stats.getMonthlyStats().isEmpty()) {
            sb.append("\n【月度透析数据】\n");
            for (Map<String, Object> m : stats.getMonthlyStats()) {
                sb.append("- ").append(m.get("month"))
                        .append("：平均体重增长 ").append(fmt(m.get("avg_weight_gain")))
                        .append(" kg，平均超滤量 ").append(fmt(m.get("avg_uf_amount"))).append(" kg\n");
            }
        }

        BigDecimal refDry = resolveReferenceDryWeight(dryWeightList, timeType, timeValue);
        sb.append("\n【系统干体重测算参考（用于校验结论，请勿原样照抄）】\n");
        sb.append(buildDryWeightCalcHint(stats, refDry));

        sb.append(analysisOutputContract());

        return sb.toString();
    }

    private void appendDryWeightSection(StringBuilder sb, List<DryWeightMonthly> dryWeightList,
                                        String timeType, String timeValue) {
        List<DryWeightMonthly> inPeriod = filterDryWeightsInPeriod(dryWeightList, timeType, timeValue);
        sb.append("\n【周期内月度干体重设置】\n");
        if (inPeriod.isEmpty()) {
            sb.append(text("- No dry weight recorded for this period.\n", "- 本周期未录入干体重。\n"));
            return;
        }
        for (DryWeightMonthly d : inPeriod) {
            sb.append("- ").append(d.getYearMonth())
                    .append(": ").append(fmt(d.getDryWeight())).append(" kg\n");
        }
    }

    private void appendOffVsDrySection(StringBuilder sb, DialysisStatsVO chartData) {
        if (chartData.getOffWeightList() == null || chartData.getDryWeightList() == null) {
            return;
        }
        List<BigDecimal> diffs = new ArrayList<>();
        int size = Math.min(chartData.getOffWeightList().size(), chartData.getDryWeightList().size());
        for (int i = 0; i < size; i++) {
            BigDecimal off = chartData.getOffWeightList().get(i);
            BigDecimal dry = chartData.getDryWeightList().get(i);
            if (off != null && dry != null) {
                diffs.add(off.subtract(dry).setScale(2, RoundingMode.HALF_UP));
            }
        }
        if (diffs.isEmpty()) {
            return;
        }
        BigDecimal sum = diffs.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgDiff = sum.divide(new BigDecimal(diffs.size()), 2, RoundingMode.HALF_UP);
        sb.append("\n【透后体重与干体重差值（透后体重减干体重，正值表示透后偏重）】\n");
        sb.append("- 周期平均差值：").append(avgDiff).append(" kg\n");
        sb.append("- 单次差值范围：")
                .append(diffs.stream().min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO))
                .append(" ~ ")
                .append(diffs.stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO))
                .append(" kg\n");
    }

    private String buildDryWeightCalcHint(DialysisStatsVO stats, BigDecimal refDry) {
        if (refDry == null || stats.getDehydrationMatchRate() == null) {
            return text("- Missing dry weight or ultrafiltration data. No estimate is available.\n",
                    "- 缺少周期内的干体重或超滤评估数据，无法测算。\n");
        }
        BigDecimal avgOff = stats.getAvgOffWeight();
        if (avgOff == null) {
            return "- 参考干体重为 " + fmt(refDry) + " kg，缺少有效的平均透后体重。\n";
        }
        BigDecimal gap = avgOff.subtract(refDry).setScale(2, RoundingMode.HALF_UP);
        long insufficient = nvl(stats.getInsufficientCount());
        long tooMuch = nvl(stats.getTooMuchCount());
        long total = nvl(stats.getTotalCount());

        StringBuilder hint = new StringBuilder();
        hint.append("- 当前参考干体重：").append(fmt(refDry)).append(" kg\n");
        hint.append("- 周期平均透后体重：").append(fmt(avgOff)).append(" kg\n");
        hint.append("- 平均透后体重与干体重差值：").append(gap).append(" kg\n");

        BigDecimal suggestedDelta = BigDecimal.ZERO;
        if (total > 0) {
            if (insufficient > tooMuch && gap.compareTo(new BigDecimal("0.3")) > 0) {
                suggestedDelta = gap.min(new BigDecimal("1.0")).setScale(1, RoundingMode.HALF_UP);
                hint.append("- 测算趋势：建议上调干体重约 +").append(suggestedDelta).append(" kg\n");
            } else if (tooMuch > insufficient && gap.compareTo(new BigDecimal("-0.3")) < 0) {
                suggestedDelta = gap.max(new BigDecimal("-1.0")).setScale(1, RoundingMode.HALF_UP);
                hint.append("- 测算趋势：建议下调干体重约 ").append(suggestedDelta).append(" kg\n");
            } else {
                hint.append("- 测算趋势：暂时维持当前干体重（0 kg）\n");
            }
        }
        BigDecimal target = refDry.add(suggestedDelta).setScale(2, RoundingMode.HALF_UP);
        hint.append("- 测算目标干体重约：").append(fmt(target)).append(" kg\n");
        return hint.toString();
    }

    private BigDecimal resolveReferenceDryWeight(List<DryWeightMonthly> dryWeightList,
                                                 String timeType, String timeValue) {
        List<DryWeightMonthly> inPeriod = filterDryWeightsInPeriod(dryWeightList, timeType, timeValue);
        if (!inPeriod.isEmpty()) {
            return inPeriod.get(0).getDryWeight();
        }
        return null;
    }

    private List<DryWeightMonthly> filterDryWeightsInPeriod(List<DryWeightMonthly> all,
                                                            String timeType, String timeValue) {
        if (all == null || all.isEmpty()) {
            return Collections.emptyList();
        }
        if (timeValue == null || timeValue.isEmpty()) {
            return all.stream()
                    .sorted(Comparator.comparing(DryWeightMonthly::getYearMonth).reversed())
                    .collect(Collectors.toList());
        }
        // 只取与统计周期重叠的月份，跨月周包含两个月，禁止借用其他月份的参考值。
        org.familyhealthcare.util.HealthDateRange range = org.familyhealthcare.util.HealthDateRange.of(timeType, timeValue);
        String first = java.time.YearMonth.from(range.from).toString();
        String last = java.time.YearMonth.from(range.to).toString();
        return all.stream()
                .filter(d -> d.getYearMonth() != null && d.getYearMonth().compareTo(first) >= 0
                        && d.getYearMonth().compareTo(last) <= 0)
                .sorted(Comparator.comparing(DryWeightMonthly::getYearMonth).reversed())
                .collect(Collectors.toList());
    }

    private String formatPeriod(String timeType, String timeValue) {
        if (timeValue == null || timeValue.isEmpty()) return text("All recorded data", "全部历史记录");
        switch (timeType == null ? "" : timeType.toLowerCase(Locale.ROOT)) {
            case "year": return text("Year ", "年度：") + timeValue;
            case "week": return text("Week ", "周：") + timeValue;
            default: return text("Month ", "月份：") + timeValue;
        }
    }

    private long nvl(Long val) {
        return val != null ? val : 0L;
    }

    private String fmt(Object val) {
        if (val == null) {
            return text("unavailable", "暂无数据");
        }
        if (val instanceof BigDecimal) {
            return ((BigDecimal) val).setScale(2, RoundingMode.HALF_UP).toString();
        }
        return val.toString();
    }

    private String analysisOutputContract() {
        StringBuilder contract = new StringBuilder(text(
                "\nWrite a concise analysis of weight, fluid removal, blood pressure, risks, diet and follow-up. End with the heading 【Dry weight adjustment conclusion】 and four labeled lines: Adjustment needed, Suggested adjustment, Suggested target dry weight, Rationale. Treat any treatment adjustment as a suggestion requiring clinician review.\n",
                "\n请简洁分析体重、液体清除、血压、风险、饮食与复诊安排。末尾使用标题【干体重调整结论】，包含四行：是否需要调整、建议调整量、建议目标干体重、调整理由。所有治疗调整建议均须医生复核。\n"));
        contract.append("Use a final ```json block with these exact compatibility keys; localize narrative values, keep Yes/No as protocol values, and use null when a value cannot be determined. Never invent missing measurements or a treatment recommendation.\n");
        contract.append("{\"YesNoadjustment needed\":null,\"recommendationadjustment amount\":null,\"recommendationtargetDry Weight\":null,\"adjustment rationale\":null,\"Weightcontrol assessment\":null,\"fluid removal assessment\":null,\"Blood Pressurecontrol assessment\":null,\"primaryRiskNotice\":null,\"dietrecommendation\":null,\"fluid intake controlrecommendation\":null,\"exerciserecommendation\":null,\"medicationrecommendation\":null,\"follow-upfollow-up examinationrecommendation\":null,\"complicationRiskassessment\":null,\"medicationDetailedrecommendation\":null,\"Blood Pressuretrend summary\":null}\n");
        return contract.toString();
    }

    private String analysisSystemPrompt(boolean structured) {
        String instruction = "You are a family-health record analysis assistant. Use only the supplied records, identify uncertainty, and do not treat a summary as a diagnosis or an authorized prescription change. Preserve original names, quoted clinical text, units and required medical acronyms. "
                + text("Write all narrative headings, explanations and JSON text values in English. ", "所有面向读者的标题、说明及 JSON 文本值必须使用简体中文。 ");
        return instruction + (structured ? analysisOutputContract() : text(
                "Follow the requested general-health sections. Do not add a dialysis-only conclusion or a JSON block unless requested.",
                "按请求的家庭健康分析结构作答；不要额外添加仅适用于透析的结论或 JSON 数据块。"));
    }

    private String callDeepSeek(String prompt) {
        return callDeepSeek(prompt, true);
    }

    private String callDeepSeek(String prompt, boolean structured) {
        // 手动分析和自动任务共用此入口。配置不全时不会发出请求，任务可以明确记为失败。
        if (!StringUtils.hasText(apiKey) || !StringUtils.hasText(apiUrl)) {
            throw new AiAnalysisException(AiAnalysisException.Reason.CONFIGURATION_MISSING);
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            Map<String, Object> systemMsg = new HashMap<>();
            systemMsg.put("role", "system");
            systemMsg.put("content", analysisSystemPrompt(structured));

            Map<String, Object> userMsg = new HashMap<>();
            userMsg.put("role", "user");
            userMsg.put("content", prompt);

            List<Map<String, Object>> messages = new ArrayList<>();
            messages.add(systemMsg);
            messages.add(userMsg);

            Map<String, Object> body = new HashMap<>();
            body.put("model", apiModel);
            body.put("messages", messages);
            body.put("temperature", 0.4);
            body.put("max_tokens", 2048);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            String url = apiUrl.replace("/responses", "/chat/completions");
            if (!url.endsWith("/chat/completions")) {
                url = url + "/chat/completions";
            }

            String response = restTemplate.postForObject(url, entity, String.class);
            try {
                JSONObject json = JSON.parseObject(response);
                if (json == null || !(json.get("choices") instanceof com.alibaba.fastjson2.JSONArray))
                    throw new AiAnalysisException(AiAnalysisException.Reason.INVALID_RESPONSE);
                com.alibaba.fastjson2.JSONArray choices = (com.alibaba.fastjson2.JSONArray) json.get("choices");
                if (choices.isEmpty() || !(choices.get(0) instanceof JSONObject))
                    throw new AiAnalysisException(AiAnalysisException.Reason.INVALID_RESPONSE);
                Object message = ((JSONObject) choices.get(0)).get("message");
                if (!(message instanceof JSONObject)) throw new AiAnalysisException(AiAnalysisException.Reason.INVALID_RESPONSE);
                Object value = ((JSONObject) message).get("content");
                if (value == null) throw new AiAnalysisException(AiAnalysisException.Reason.EMPTY_RESULT);
                if (!(value instanceof String)) throw new AiAnalysisException(AiAnalysisException.Reason.INVALID_RESPONSE);
                String content = (String) value;
                if (content.trim().isEmpty()) throw new AiAnalysisException(AiAnalysisException.Reason.EMPTY_RESULT);
                return content;
            } catch (AiAnalysisException failure) { throw failure; }
            catch (RuntimeException malformed) { throw new AiAnalysisException(AiAnalysisException.Reason.INVALID_RESPONSE); }

        } catch (AiAnalysisException failure) {
            throw failure;
        } catch (org.springframework.web.client.RestClientResponseException failure) {
            int status = failure.getRawStatusCode();
            throw new AiAnalysisException(AiAnalysisException.Reason.HTTP_FAILURE, status == 408 || status >= 500 || status < 400);
        } catch (org.springframework.web.client.ResourceAccessException failure) {
            throw new AiAnalysisException(AiAnalysisException.Reason.TRANSPORT_FAILURE, true);
        } catch (RuntimeException failure) {
            throw new AiAnalysisException(AiAnalysisException.Reason.TRANSPORT_FAILURE, true);
        }
    }

    /** Never turn missing structured output into a clinical recommendation. */
    private String ensureDryWeightConclusion(String content) {
        if (content == null) return "";
        if (content.contains("【Dry weight adjustment conclusion】") || content.contains("【干体重调整结论】")
                || content.contains("【Dry Weightadjustment conclusion】")) return content;
        return content + text(
                "\n\n【Dry weight adjustment conclusion】\nA structured conclusion is unavailable; clinician review is required. No adjustment amount or target weight has been established.\n",
                "\n\n【干体重调整结论】\nAI 未返回结构化结论，需要人工复核。尚未确定调整量或目标干体重。\n");
    }
}
