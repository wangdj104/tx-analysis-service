<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="健康报告导出" description="生成综合健康数据报告，包括透析趋势、血压分析和营养日记。" eyebrow="健康照护 · 记录与管理">
          <p class="record-patient-context">档案编号 <strong>{{ currentPatientId ? currentPatientId : '请先选择患者' }}</strong> · {{ currentPatientName }}</p>
        </WorkspacePageHeader>

        <div class="content-panel">
          <el-button class="execution-report-choice" :aria-expanded="showCareExecution" @click="showCareExecution=!showCareExecution">照护执行报告 · 当前事项CSV / 期间事件CSV</el-button>
          <ExecutionReportPanel v-if="showCareExecution && currentPatientId" :patient-id="currentPatientId"/>
          <p v-else-if="showCareExecution" role="status">请先选择患者</p>
          <el-form v-if="!showCareExecution" :model="form" label-width="auto" class="report-export-form" ref="formRef" :rules="rules" :disabled="exporting || previewing">
            <el-row :gutter="16">
              <el-col :xs="24" :md="12">
                <el-form-item label="报告类型" prop="reportType">
                  <el-select v-model="form.reportType" style="width: 100%">
                    <el-option v-for="opt in reportTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="导出格式" prop="format">
                  <el-select v-model="form.format" style="width: 100%">
                    <el-option label="HTML 网页" value="html" />
                    <el-option label="PDF 文件" value="pdf" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row :gutter="16">
              <el-col :xs="24" :md="12">
                <el-form-item label="时间维度" prop="timeType">
                  <el-select v-model="form.timeType" style="width: 100%">
                    <el-option label="按月" value="month" />
                    <el-option label="按周" value="week" />
                    <el-option label="按年" value="year" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="时间范围" prop="timeValue">
                  <el-date-picker
                    v-model="form.timeValue"
                    :type="form.timeType === 'week' ? 'date' : form.timeType"
                    :value-format="form.timeType === 'year' ? 'YYYY' : form.timeType === 'month' ? 'YYYY-MM' : 'YYYY-MM-DD'"
                    placeholder="选择时间"
                    style="width: 100%"
                    :clearable="false"
                  />
                </el-form-item>
              </el-col>
            </el-row>
            <section class="report-export-scope" aria-live="polite">
              <strong>报告对象：{{ currentPatientName || '—' }} · 档案 #{{ currentPatientId || '—' }}</strong>
              <p>{{ reportTypeOptions.find(option => option.value === form.reportType)?.label || '—' }} · {{ form.format.toUpperCase() }}</p>
              <p>日期范围（含首尾）：{{ reportDateRange ? `${reportDateRange.from} – ${reportDateRange.to}` : '请选择日期范围' }}</p>
              <p>报告包含个人健康信息，不是匿名数据。分享前请核对内容和接收人。</p>
            </section>
            <el-form-item class="report-export-actions">
              <el-button type="primary" @click="handleExport" :loading="exporting">
                <el-icon><Download /></el-icon>生成并下载报告
              </el-button>
              <el-button @click="handlePreview" :loading="previewing">
                <el-icon><View /></el-icon>在线预览
              </el-button>
            </el-form-item>
          </el-form>

          <div v-if="!showCareExecution && previewHtml" style="margin-top: 16px; border: 1px solid var(--line); border-radius: 8px; overflow: hidden;">
            <div style="padding: 12px 16px; background: var(--surface-subtle); border-bottom: 1px solid var(--line); display: flex; justify-content: space-between; align-items: center;">
              <span style="font-weight: 600; color: var(--ink-800);">报告预览</span>
              <el-button type="primary" size="small" @click="handleExport" :disabled="exporting || previewing">下载</el-button>
            </div>
            <iframe sandbox="" title="报告预览" :srcdoc="previewHtml" class="report-preview-frame"></iframe>
          </div>
        </div>
      </div>
    </el-main>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import ExecutionReportPanel from '@/components/care-plan/ExecutionReportPanel.vue';
import { ref, reactive, onMounted, onUnmounted, computed, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { Download, View } from '@element-plus/icons-vue';
import * as echarts from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';
import { LineChart, BarChart, PieChart } from 'echarts/charts';
import { GridComponent, TooltipComponent, LegendComponent, TitleComponent, ToolboxComponent } from 'echarts/components';
import { exportDateRange } from '@/utils/exportPresentation';
import { generateReport } from '@/api/healthReport.js';
import { getChartData, getStats } from '@/api/dialysis.js';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { useMenuPermission } from '@/composables/useMenuPermission';

echarts.use([CanvasRenderer, LineChart, BarChart, PieChart, GridComponent, TooltipComponent, LegendComponent, TitleComponent, ToolboxComponent]);

const { currentPatientId, currentPatientName } = useCurrentPatient();
const { hasMenu } = useMenuPermission();
const showCareExecution = ref(false);
const exporting = ref(false);
const previewing = ref(false);
const previewHtml = ref('');
const formRef = ref(null);
const reportDateRange = computed(() => exportDateRange(form.timeType, form.timeValue));
let requestEpoch = 0;
let disposed = false;

function invalidateReport() {
  requestEpoch++;
  previewHtml.value = '';
  exporting.value = false;
  previewing.value = false;
}

function captureReport(format) {
  return {
    patientId: currentPatientId.value,
    reportType: form.reportType,
    format,
    timeType: form.timeType,
    timeValue: form.timeValue
  };
}

function isCurrentReport(epoch, payload) {
  return !disposed && epoch === requestEpoch && !!payload.patientId && payload.patientId === currentPatientId.value;
}

const reportTypeOptions = computed(() => {
  const options = [];
  const hasDialysis = hasMenu('/dialysis');
  const hasBpPattern = hasMenu('/health-analysis?tab=bp-pattern');
  const hasNutrition = hasMenu('/health-analysis?tab=nutrition');
  const hasBpMonitor = hasMenu('/bp-self-monitor');

  if (hasDialysis || hasBpPattern || hasNutrition || hasBpMonitor) {
    options.push({ label: hasDialysis ? '综合报告' : '综合报告（不含透析统计）', value: hasDialysis ? 'summary' : 'summary_no_dialysis' });
  }
  if (hasBpPattern) options.push({ label: '血压报告', value: 'bp' });
  if (hasNutrition) options.push({ label: '营养日记报告', value: 'nutrition' });
  if (hasBpMonitor) options.push({ label: '血压血糖报告', value: 'bp_monitor' });
  return options;
});

const form = reactive({
  reportType: '',
  format: 'html',
  timeType: 'month',
  timeValue: ''
});

onMounted(() => {
  if (reportTypeOptions.value.length > 0) {
    form.reportType = reportTypeOptions.value[0].value;
  }
});

const rules = {
  reportType: [{ required: true, message: '请选择报告类型', trigger: 'change' }],
  format: [{ required: true, message: '请选择导出格式', trigger: 'change' }],
  timeType: [{ required: true, message: '请选择时间维度', trigger: 'change' }],
  timeValue: [{ required: true, message: '请选择时间范围', trigger: 'change' }]
};

watch(currentPatientId, invalidateReport, { flush: 'sync' });
watch(form, invalidateReport, { deep: true, flush: 'sync' });
onUnmounted(() => { disposed = true; invalidateReport(); });

const commonChartConfig = {
  animation: false,
  tooltip: { trigger: 'axis', confine: true },
  legend: { bottom: 0, type: 'plain' },
  grid: { left: '3%', right: '4%', bottom: '15%', containLabel: true },
  toolbox: { feature: { saveAsImage: {} } }
};

async function buildReportPayload(format, snapshot = captureReport(format), isCurrent = () => true) {
  const payload = { ...snapshot, format };
  if (payload.reportType === 'summary' && hasMenu('/dialysis')) {
    payload.trendChartImages = await generateTrendChartImages(payload, isCurrent);
  }
  return payload;
}

async function handleExport() {
  if (exporting.value || previewing.value || disposed) return;
  if (!currentPatientId.value) { ElMessage.warning('请先选择患者。'); return; }
  if (!formRef.value) return;
  const epoch = ++requestEpoch, snapshot = captureReport(form.format);
  exporting.value = true;
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!isCurrentReport(epoch, snapshot)) return;
    if (!exportDateRange(snapshot.timeType, snapshot.timeValue)) { ElMessage.warning('请选择有效的日期范围。'); return; }
    const payload = await buildReportPayload(snapshot.format, snapshot, () => isCurrentReport(epoch, snapshot));
    if (!isCurrentReport(epoch, snapshot)) return;
    const blob = await generateReport(payload);
    if (!isCurrentReport(epoch, snapshot)) return;
    const url = window.URL.createObjectURL(blob);
    try {
      const link = document.createElement('a');
      link.href = url;
      const ext = snapshot.format === 'pdf' ? 'pdf' : 'html';
      const range = exportDateRange(snapshot.timeType, snapshot.timeValue);
      link.download = `${snapshot.reportType}_${range.from}_${range.to}.${ext}`;
      link.click();
    } finally { window.URL.revokeObjectURL(url); }
    ElMessage.success(snapshot.format === 'pdf' ? 'PDF报告已下载' : 'HTML报告已下载');
  } catch (e) {
    if (isCurrentReport(epoch, snapshot)) ElMessage.error('报告生成失败');
  } finally { if (isCurrentReport(epoch, snapshot)) exporting.value = false; }
}

async function handlePreview() {
  if (exporting.value || previewing.value || disposed) return;
  if (!currentPatientId.value) { ElMessage.warning('请先选择患者。'); return; }
  if (!formRef.value) return;
  const epoch = ++requestEpoch, snapshot = captureReport('html');
  previewing.value = true;
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!isCurrentReport(epoch, snapshot)) return;
    if (!exportDateRange(snapshot.timeType, snapshot.timeValue)) { ElMessage.warning('请选择有效的日期范围。'); return; }
    const payload = await buildReportPayload('html', snapshot, () => isCurrentReport(epoch, snapshot));
    if (!isCurrentReport(epoch, snapshot)) return;
    const blob = await generateReport(payload);
    if (!isCurrentReport(epoch, snapshot)) return;
    const html = await blob.text();
    if (isCurrentReport(epoch, snapshot)) previewHtml.value = html;
  } catch (e) {
    if (isCurrentReport(epoch, snapshot)) ElMessage.error('预览加载失败');
  } finally { if (isCurrentReport(epoch, snapshot)) previewing.value = false; }
}

async function generateTrendChartImages(snapshot = captureReport(form.format), isCurrent = () => true) {
  const [statsRes, chartRes] = await Promise.all([
    getStats(snapshot.timeType, snapshot.timeValue, snapshot.patientId),
    getChartData(snapshot.timeType, snapshot.timeValue, snapshot.patientId)
  ]);
  if (!isCurrent()) return {};
  const stats = statsRes.code === 200 ? (statsRes.data || {}) : {};
  const chart = chartRes.code === 200 ? (chartRes.data || {}) : {};
  const dates = chart.dateList || [];
  if (!dates.length) return {};

  const charts = [
    ['weightOverview', buildWeightOverviewOption(chart), 1240, 360],
    ['onWeight', buildOnWeightOption(chart), 600, 320],
    ['offWeight', buildOffWeightOption(chart), 600, 320],
    ['uf', buildUfOption(chart), 600, 320],
    ['dailyGain', buildDailyGainOption(chart), 600, 320],
    ['bp', buildBpOption(chart), 600, 320],
    ['dehydration', buildDehydrationOption(stats), 600, 320]
  ];
  if ((stats.monthlyStats || []).length) {
    charts.push(['monthly', buildMonthlyOption(stats.monthlyStats), 1240, 360]);
  }

  const images = {};
  for (const [key, option, width, height] of charts) {
    images[key] = renderChartImage(option, width, height);
  }
  return images;
}

function renderChartImage(option, width, height) {
  const el = document.createElement('div');
  el.style.position = 'fixed';
  el.style.left = '-10000px';
  el.style.top = '-10000px';
  el.style.width = `${width}px`;
  el.style.height = `${height}px`;
  el.style.background = '#fff';
  document.body.appendChild(el);
  let chart;
  try {
    chart = echarts.init(el, null, { renderer: 'canvas', width, height });
    chart.setOption(option);
    return chart.getDataURL({ type: 'png', pixelRatio: 2, backgroundColor: '#fff' });
  } finally {
    try { chart?.dispose(); } finally { document.body.removeChild(el); }
  }
}

function buildWeightOverviewOption(chart) {
  return {
    ...commonChartConfig,
    xAxis: { type: 'category', data: chart.dateList || [], axisLabel: { rotate: 30, fontSize: 10 } },
    yAxis: [
      { type: 'value', name: '体重 kg', scale: true },
      { type: 'value', name: '体重增长 kg', min: 0 }
    ],
    series: [
      { name: '透前体重', type: 'line', data: chart.onWeightList || [], smooth: true, itemStyle: { color: '#6366f1' } },
      { name: '透后体重', type: 'line', data: chart.offWeightList || [], smooth: true, itemStyle: { color: '#10b981' } },
      { name: '干体重', type: 'line', data: chart.dryWeightList || [], lineStyle: { type: 'dashed', color: '#64748b' }, symbol: 'none' },
      { name: '体重增长', type: 'bar', yAxisIndex: 1, data: chart.weightGainList || [], barMaxWidth: 18, itemStyle: { color: '#38bdf8', borderRadius: [4, 4, 0, 0] } },
      { name: '3% 阈值', type: 'line', yAxisIndex: 1, data: chart.weight3pctList || [], lineStyle: { type: 'dashed', color: '#f59e0b' }, symbol: 'none' },
      { name: '5% 阈值', type: 'line', yAxisIndex: 1, data: chart.weight5pctList || [], lineStyle: { type: 'dashed', color: '#ef4444' }, symbol: 'none' }
    ]
  };
}

function buildOnWeightOption(chart) {
  return lineOption(chart.dateList, [
    { name: '透前体重', type: 'line', data: chart.onWeightList || [], smooth: true, itemStyle: { color: '#6366f1' } },
    { name: '干体重参考', type: 'line', data: chart.dryWeightList || [], lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' }
  ]);
}

function buildOffWeightOption(chart) {
  return lineOption(chart.dateList, [
    { name: '透后体重', type: 'line', data: chart.offWeightList || [], smooth: true, itemStyle: { color: '#10b981' } },
    { name: '干体重参考', type: 'line', data: chart.dryWeightList || [], lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' }
  ]);
}

function buildUfOption(chart) {
  return lineOption(chart.dateList, [
    { name: '透析间期体重增长', type: 'line', data: chart.weightGainList || [], smooth: true, itemStyle: { color: '#3b82f6' } },
    { name: '超滤量', type: 'line', data: chart.ufAmountList || [], smooth: true, itemStyle: { color: '#10b981' } },
    { name: '3% 阈值', type: 'line', data: chart.weight3pctList || [], lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' },
    { name: '5% 阈值', type: 'line', data: chart.weight5pctList || [], lineStyle: { type: 'dashed', color: '#F56C6C' }, symbol: 'none' }
  ]);
}

function buildDailyGainOption(chart) {
  return {
    ...lineOption(chart.dateList, [
      { name: '日均体重增长', type: 'line', data: chart.dailyWeightGainList || [], smooth: true, areaStyle: { opacity: 0.12 }, itemStyle: { color: '#8b5cf6' } }
    ]),
    yAxis: { type: 'value', name: 'kg/天' }
  };
}

function buildBpOption(chart) {
  const dates = chart.dateList || [];
  return {
    ...lineOption(dates, [
      { name: '收缩压', type: 'line', data: chart.systolicBpList || [], smooth: true, itemStyle: { color: '#ef4444' } },
      { name: '舒张压', type: 'line', data: chart.diastolicBpList || [], smooth: true, itemStyle: { color: '#3b82f6' } },
      { name: '理想收缩压', type: 'line', data: dates.map(() => 130), lineStyle: { type: 'dashed', color: '#67C23A' }, symbol: 'none' },
      { name: '理想舒张压', type: 'line', data: dates.map(() => 80), lineStyle: { type: 'dashed', color: '#67C23A' }, symbol: 'none' }
    ]),
    yAxis: { type: 'value', min: 40 }
  };
}

function buildDehydrationOption(stats) {
  return {
    animation: false,
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, type: 'plain' },
    series: [{
      type: 'pie', radius: ['40%', '70%'], avoidLabelOverlap: false,
      itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
      label: { show: true, formatter: '{b}: {c} ({d}%)' },
      data: [
        { value: stats.tooMuchCount || 0, name: '超滤过量', itemStyle: { color: '#ef4444' } },
        { value: stats.insufficientCount || 0, name: '超滤不足', itemStyle: { color: '#f59e0b' } },
        { value: stats.matchCount || 0, name: '超滤达标', itemStyle: { color: '#10b981' } }
      ]
    }]
  };
}

function buildMonthlyOption(monthlyStats) {
  return {
    ...commonChartConfig,
    xAxis: { type: 'category', data: monthlyStats.map(m => m.month) },
    yAxis: { type: 'value' },
    series: [
      { name: '平均透析间期体重增长', type: 'bar', data: monthlyStats.map(m => m.avg_weight_gain == null ? null : Number(m.avg_weight_gain).toFixed(2)), itemStyle: { color: '#409EFF' } },
      { name: '平均超滤量', type: 'bar', data: monthlyStats.map(m => m.avg_uf_amount == null ? null : Number(m.avg_uf_amount).toFixed(2)), itemStyle: { color: '#67C23A' } }
    ]
  };
}

function lineOption(dates = [], series = []) {
  return {
    ...commonChartConfig,
    xAxis: { type: 'category', data: dates || [], axisLabel: { rotate: 30, fontSize: 10 } },
    yAxis: { type: 'value', scale: true },
    series
  };
}
</script>

<style scoped src="@/styles/module-layout.css"></style>

<style scoped>
.report-preview-frame {
  width: 100%;
  height: 500px;
  border: none;
}
@media (max-width: 768px) {
  .report-preview-frame {
    height: 360px;
  }
}
</style>

<style scoped>
.execution-report-choice {
  min-height: 44px;
  height: auto;
  padding: 10px 16px;
  margin-bottom: 16px;
  max-width: 100%;
  white-space: normal;
  text-align: left;
  line-height: 1.5;
}
.execution-report-choice:focus-visible { outline: 3px solid var(--care-600); outline-offset: 2px; }
.report-export-form :deep(.el-form-item__label) { white-space: nowrap; flex-shrink: 0; }
.report-export-form :deep(.el-form-item__content) { min-width: 0; }
.report-export-actions :deep(.el-form-item__content) { gap: 12px; }
.report-export-actions :deep(.el-button) {
  min-height: 44px;
  height: auto;
  max-width: 100%;
  margin-left: 0;
  padding-block: 10px;
  white-space: normal;
  line-height: 1.5;
}
@media (max-width: 768px) {
  .report-export-form :deep(.el-form-item) { display: block; }
  .report-export-form :deep(.el-form-item__label-wrap) { margin-left: 0 !important; }
  .report-export-form :deep(.el-form-item__label) {
    justify-content: flex-start;
    height: auto;
    margin-bottom: 8px;
    padding-right: 0;
    line-height: 1.5;
  }
  .report-export-form :deep(.el-form-item__content) { margin-left: 0 !important; }
}
</style>

<style scoped>.report-export-scope{padding:16px;margin-bottom:16px;background:var(--care-50);border:1px solid var(--line);border-radius:10px;overflow-wrap:anywhere}.report-export-scope p{line-height:1.6;margin:8px 0}</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.execution-report-choice { display: flex; width: 100%; min-height: 52px; height: auto; justify-content: flex-start; margin-bottom: 24px; padding: 12px 16px; text-align: left; white-space: normal; line-height: 1.6; }
.report-export-form { max-width: 940px; }
.report-export-scope { border-left: 3px solid var(--care-600); padding: 18px 20px; }
.report-export-actions :deep(.el-form-item__content) { gap: 10px; }
.report-export-actions :deep(.el-button) { min-height: 44px; margin: 0; }
@media (max-width: 640px) { .report-export-actions :deep(.el-button) { width: 100%; height: auto; white-space: normal; line-height: 1.6; } }
</style>
