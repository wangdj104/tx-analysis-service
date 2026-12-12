package org.familyhealthcare.service.impl;

import org.familyhealthcare.entity.BpPatternAnalysis;
import org.familyhealthcare.entity.DialysisRecord;
import org.familyhealthcare.mapper.BpPatternAnalysisMapper;
import org.familyhealthcare.service.BpPatternAnalysisService;
import org.familyhealthcare.service.DialysisRecordService;
import org.familyhealthcare.util.CurrentUserUtil;
import org.familyhealthcare.util.DataScopeHelper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import static org.familyhealthcare.util.ExportLocalization.text;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Blood Pressure Pattern AnalysisServiceimplement
 */
@Service
public class BpPatternAnalysisServiceImpl extends ServiceImpl<BpPatternAnalysisMapper, BpPatternAnalysis> implements BpPatternAnalysisService {

    @Autowired
    private DataScopeHelper dataScopeHelper;

    @Autowired
    private DialysisRecordService dialysisRecordService;

    @Override
    public BpPatternAnalysis analyze(Long patientId, String timeType, String timeValue) {
        if (patientId == null) throw new IllegalStateException("Select a patient");
        dataScopeHelper.requirePatient(patientId);
        Long userId = dataScopeHelper.requireUserId();

        List<DialysisRecord> records = dialysisRecordService.listByFilter(timeType, timeValue, patientId);
        if (records == null || records.isEmpty()) throw new IllegalArgumentException(text("No dialysis records for this period.", "所选时段没有透析记录。"));

        // 单项平均值可独立统计，相关性只使用同次透析同时记录的增重和收缩压。
        List<Integer> systolicList = new ArrayList<>();
        List<Integer> diastolicList = new ArrayList<>();
        List<BigDecimal> weightGainList = new ArrayList<>();
        List<BigDecimal> ufAmountList = new ArrayList<>();
        List<Integer> pairedSystolic = new ArrayList<>();
        int lowBpCount = 0;
        int highBpCount = 0;

        for (DialysisRecord r : records) {
            if (r.getSystolicBp() != null) {
                systolicList.add(r.getSystolicBp());
                if (r.getSystolicBp() < 90) lowBpCount++;
                if (r.getSystolicBp() > 140) highBpCount++;
                if (r.getWeightGain() != null && !"INCOMPLETE".equals(r.getRecordType())) {
                    weightGainList.add(r.getWeightGain());
                    pairedSystolic.add(r.getSystolicBp());
                }
            }
            if (r.getDiastolicBp() != null) diastolicList.add(r.getDiastolicBp());
            if (r.getUfAmount() != null) ufAmountList.add(r.getUfAmount());
        }
        if (systolicList.isEmpty() && diastolicList.isEmpty()) {
            throw new IllegalArgumentException(text("No blood pressure readings for this period.", "所选时段没有血压读数。"));
        }

        BpPatternAnalysis analysis = new BpPatternAnalysis();
        analysis.setPatientId(patientId);
        analysis.setUserId(userId);
        analysis.setAnalysisDate(LocalDate.now());
        analysis.setTimeType(timeType);
        analysis.setTimeValue(timeValue);

        // calculateaverageBP
        if (!systolicList.isEmpty()) {
            double avgSys = systolicList.stream().mapToInt(i -> i).average().orElse(0);
            analysis.setAvgSystolic(BigDecimal.valueOf(avgSys).setScale(1, RoundingMode.HALF_UP));
            analysis.setMaxSystolic(systolicList.stream().mapToInt(i -> i).max().orElse(0));
            analysis.setMinSystolic(systolicList.stream().mapToInt(i -> i).min().orElse(0));
            // standard deviation
            double variance = systolicList.stream()
                    .mapToDouble(i -> Math.pow(i - avgSys, 2)).average().orElse(0);
            analysis.setStdDeviation(BigDecimal.valueOf(Math.sqrt(variance)).setScale(2, RoundingMode.HALF_UP));
        }
        if (!diastolicList.isEmpty()) {
            double avgDia = diastolicList.stream().mapToInt(i -> i).average().orElse(0);
            analysis.setAvgDiastolic(BigDecimal.valueOf(avgDia).setScale(1, RoundingMode.HALF_UP));
        }
        // 每次透析只有单次血压，不能据此判断体位变化，保留空值。
        if (!systolicList.isEmpty()) {
            analysis.setLowBpCount(lowBpCount);
            analysis.setHighBpCount(highBpCount);
        }

        // Average ultrafiltration volume
        if (!ufAmountList.isEmpty()) {
            double avgUf = ufAmountList.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
            analysis.setAvgUfAmount(BigDecimal.valueOf(avgUf).setScale(2, RoundingMode.HALF_UP));
        }

        analysis.setCorrelationWeightGainBp(calculatePearsonCorrelation(weightGainList, pairedSystolic));
        analysis.setAnalysisSummary(summaryFor(analysis));
        baseMapper.insert(analysis);
        return analysis;
    }

    private String summaryFor(BpPatternAnalysis analysis) {
        int lowBpCount = analysis.getLowBpCount() == null ? 0 : analysis.getLowBpCount();
        int highBpCount = analysis.getHighBpCount() == null ? 0 : analysis.getHighBpCount();
        StringBuilder summary = new StringBuilder();
        if (analysis.getAvgSystolic() != null) {
            summary.append(text("Average systolic pressure ", "平均收缩压 ")).append(analysis.getAvgSystolic()).append(text(" mmHg, ", " mmHg，"));
            summary.append(text("Range ", "变化范围 ")).append(analysis.getMinSystolic()).append("-").append(analysis.getMaxSystolic()).append(text(" mmHg. ", " mmHg。"));
        }
        if (analysis.getStdDeviation() != null && analysis.getStdDeviation().compareTo(BigDecimal.valueOf(15)) > 0) {
            summary.append(text("Blood pressure variability is relatively high (standard deviation ", "血压变异较大（标准差 ")).append(analysis.getStdDeviation()).append(text("); review is needed. ", "），需要关注。"));
        }
        if (lowBpCount > 0) summary.append(text("Low blood pressure (<90): ", "低血压（<90）：")).append(lowBpCount).append(text(" occurrences. ", " 次。"));
        if (highBpCount > 0) summary.append(text("High blood pressure (>140): ", "高血压（>140）：")).append(highBpCount).append(text(" occurrences. ", " 次。"));
        return summary.toString();
    }

    private BigDecimal calculatePearsonCorrelation(List<BigDecimal> x, List<Integer> y) {
        int n = Math.min(x.size(), y.size());
        if (n < 2) return null;
        double sumX = 0, sumY = 0;
        for (int i = 0; i < n; i++) { sumX += x.get(i).doubleValue(); sumY += y.get(i); }
        double meanX = sumX / n, meanY = sumY / n;
        double covXY = 0, varX = 0, varY = 0;
        for (int i = 0; i < n; i++) {
            double dx = x.get(i).doubleValue() - meanX;
            double dy = y.get(i) - meanY;
            covXY += dx * dy;
            varX += dx * dx;
            varY += dy * dy;
        }
        if (varX == 0 || varY == 0) return null;
        return BigDecimal.valueOf(covXY / Math.sqrt(varX * varY)).setScale(3, RoundingMode.HALF_UP);
    }

    @Override
    public List<BpPatternAnalysis> listByPatient(Long patientId) {
        if (patientId == null) return java.util.Collections.emptyList();
        Long userId = dataScopeHelper.requireUserId();
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<BpPatternAnalysis> qw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        if (!CurrentUserUtil.isAdmin()) dataScopeHelper.applyUserScope(qw);
        qw.eq("patient_id", patientId).orderByDesc("analysis_date", "id");
        List<BpPatternAnalysis> rows = baseMapper.selectList(qw);
        for (BpPatternAnalysis row : rows) {
            // 旧版始终写入体位性计数，跨日推断和错位配对的结果都不再展示，不回写历史数据。
            if (row.getOrthostaticCount() != null) {
                row.setOrthostaticCount(null);
                row.setCorrelationWeightGainBp(null);
                row.setAnalysisSummary(summaryFor(row));
            }
            if (row.getAvgSystolic() == null) {
                row.setLowBpCount(null);
                row.setHighBpCount(null);
            }
        }
        return rows;
    }

    @Override
    public boolean deleteOwned(Long id) {
        BpPatternAnalysis existing = getById(id);
        if (existing == null) return false;
        dataScopeHelper.requirePatientOrOwner(existing.getPatientId(), existing.getUserId());
        return removeById(id);
    }
}
