<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="Health report export" description="Generate a comprehensive health report with dialysis trends, blood pressure analysis, and nutrition records" eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ currentPatientId ? currentPatientId : 'Select a patient' }}</strong> · {{ currentPatientName }}</p>
        </WorkspacePageHeader>

        <div class="content-panel">
          <el-button class="execution-report-choice" :aria-expanded="showCareExecution" @click="showCareExecution=!showCareExecution">Care execution report · Current actions CSV / Period events CSV</el-button>
          <ExecutionReportPanel v-if="showCareExecution && currentPatientId" :patient-id="currentPatientId"/>
          <p v-else-if="showCareExecution" role="status">Select a patient first</p>
          <el-form v-if="!showCareExecution" :model="form" label-width="auto" class="report-export-form" ref="formRef" :rules="rules" :disabled="exporting || previewing">
            <el-row :gutter="16">
              <el-col :xs="24" :md="12">
                <el-form-item label="Report type" prop="reportType">
                  <el-select v-model="form.reportType" style="width: 100%">
                    <el-option v-for="opt in reportTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="Export format" prop="format">
                  <el-select v-model="form.format" style="width: 100%">
                    <el-option label="HTML page" value="html" />
                    <el-option label="PDF file" value="pdf" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row :gutter="16">
              <el-col :xs="24" :md="12">
                <el-form-item label="Time dimension" prop="timeType">
                  <el-select v-model="form.timeType" style="width: 100%">
                    <el-option label="Monthly" value="month" />
                    <el-option label="Weekly" value="week" />
                    <el-option label="Yearly" value="year" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="Time range" prop="timeValue">
                  <el-date-picker
                    v-model="form.timeValue"
                    :type="form.timeType === 'week' ? 'date' : form.timeType"
                    :value-format="form.timeType === 'year' ? 'YYYY' : form.timeType === 'month' ? 'YYYY-MM' : 'YYYY-MM-DD'"
                    placeholder="Select a time period"
                    style="width: 100%"
                    :clearable="false"
                  />
                </el-form-item>
              </el-col>
            </el-row>
            <section class="report-export-scope" aria-live="polite">
              <strong>Report for: {{ currentPatientName || '—' }} · Record #{{ currentPatientId || '—' }}</strong>
              <p>{{ reportTypeOptions.find(option => option.value === form.reportType)?.label || '—' }} · {{ form.format.toUpperCase() }}</p>
              <p>Inclusive dates: {{ reportDateRange ? `${reportDateRange.from} – ${reportDateRange.to}` : 'Select a date range' }}</p>
              <p>This report contains personal health information and is not anonymized. Check its contents and recipient before sharing.</p>
            </section>
            <el-form-item class="report-export-actions">
              <el-button type="primary" @click="handleExport" :loading="exporting">
                <el-icon><Download /></el-icon>Generate and download report
              </el-button>
              <el-button @click="handlePreview" :loading="previewing">
                <el-icon><View /></el-icon>Preview online
              </el-button>
            </el-form-item>
          </el-form>

          <div v-if="!showCareExecution && previewHtml" style="margin-top: 16px; border: 1px solid var(--line); border-radius: 8px; overflow: hidden;">
            <div style="padding: 12px 16px; background: var(--surface-subtle); border-bottom: 1px solid var(--line); display: flex; justify-content: space-between; align-items: center;">
              <span style="font-weight: 600; color: var(--ink-800);">Report preview</span>
              <el-button type="primary" size="small" @click="handleExport" :disabled="exporting || previewing">Download</el-button>
            </div>
            <iframe sandbox="" title="Report preview" :srcdoc="previewHtml" class="report-preview-frame"></iframe>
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
    options.push({ label: hasDialysis ? 'Comprehensive report' : 'Comprehensive report (excluding dialysis statistics)', value: hasDialysis ? 'summary' : 'summary_no_dialysis' });
  }
  if (hasBpPattern) options.push({ label: 'Blood pressure report', value: 'bp' });
  if (hasNutrition) options.push({ label: 'Nutrition diary report', value: 'nutrition' });
  if (hasBpMonitor) options.push({ label: 'Blood pressure and glucose report', value: 'bp_monitor' });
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
  reportType: [{ required: true, message: 'Select a report type', trigger: 'change' }],
  format: [{ required: true, message: 'Select an export format', trigger: 'change' }],
  timeType: [{ required: true, message: 'Select a time dimension', trigger: 'change' }],
  timeValue: [{ required: true, message: 'Select a time range', trigger: 'change' }]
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
  if (!currentPatientId.value) { ElMessage.warning('Select a patient first.'); return; }
  if (!formRef.value) return;
  const epoch = ++requestEpoch, snapshot = captureReport(form.format);
  exporting.value = true;
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!isCurrentReport(epoch, snapshot)) return;
    if (!exportDateRange(snapshot.timeType, snapshot.timeValue)) { ElMessage.warning('Select a valid date range.'); return; }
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
    ElMessage.success(snapshot.format === 'pdf' ? 'PDF report downloaded' : 'HTML report downloaded');
  } catch (e) {
    if (isCurrentReport(epoch, snapshot)) ElMessage.error('Failed to generate report');
  } finally { if (isCurrentReport(epoch, snapshot)) exporting.value = false; }
}

async function handlePreview() {
  if (exporting.value || previewing.value || disposed) return;
  if (!currentPatientId.value) { ElMessage.warning('Select a patient first.'); return; }
  if (!formRef.value) return;
  const epoch = ++requestEpoch, snapshot = captureReport('html');
  previewing.value = true;
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!isCurrentReport(epoch, snapshot)) return;
    if (!exportDateRange(snapshot.timeType, snapshot.timeValue)) { ElMessage.warning('Select a valid date range.'); return; }
    const payload = await buildReportPayload('html', snapshot, () => isCurrentReport(epoch, snapshot));
    if (!isCurrentReport(epoch, snapshot)) return;
    const blob = await generateReport(payload);
    if (!isCurrentReport(epoch, snapshot)) return;
    const html = await blob.text();
    if (isCurrentReport(epoch, snapshot)) previewHtml.value = html;
  } catch (e) {
    if (isCurrentReport(epoch, snapshot)) ElMessage.error('Failed to load preview');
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
      { type: 'value', name: 'Weight kg', scale: true },
      { type: 'value', name: 'weight gain kg', min: 0 }
    ],
    series: [
      { name: 'Pre-dialysis Weight', type: 'line', data: chart.onWeightList || [], smooth: true, itemStyle: { color: '#6366f1' } },
      { name: 'Post-dialysis Weight', type: 'line', data: chart.offWeightList || [], smooth: true, itemStyle: { color: '#10b981' } },
      { name: 'Dry Weight', type: 'line', data: chart.dryWeightList || [], lineStyle: { type: 'dashed', color: '#64748b' }, symbol: 'none' },
      { name: 'weight gain', type: 'bar', yAxisIndex: 1, data: chart.weightGainList || [], barMaxWidth: 18, itemStyle: { color: '#38bdf8', borderRadius: [4, 4, 0, 0] } },
      { name: '3% threshold', type: 'line', yAxisIndex: 1, data: chart.weight3pctList || [], lineStyle: { type: 'dashed', color: '#f59e0b' }, symbol: 'none' },
      { name: '5% threshold', type: 'line', yAxisIndex: 1, data: chart.weight5pctList || [], lineStyle: { type: 'dashed', color: '#ef4444' }, symbol: 'none' }
    ]
  };
}

function buildOnWeightOption(chart) {
  return lineOption(chart.dateList, [
    { name: 'Pre-dialysis Weight', type: 'line', data: chart.onWeightList || [], smooth: true, itemStyle: { color: '#6366f1' } },
    { name: 'Dry weight reference', type: 'line', data: chart.dryWeightList || [], lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' }
  ]);
}

function buildOffWeightOption(chart) {
  return lineOption(chart.dateList, [
    { name: 'Post-dialysis Weight', type: 'line', data: chart.offWeightList || [], smooth: true, itemStyle: { color: '#10b981' } },
    { name: 'Dry weight reference', type: 'line', data: chart.dryWeightList || [], lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' }
  ]);
}

function buildUfOption(chart) {
  return lineOption(chart.dateList, [
    { name: 'interdialytic weight gain', type: 'line', data: chart.weightGainList || [], smooth: true, itemStyle: { color: '#3b82f6' } },
    { name: 'ultrafiltration volume', type: 'line', data: chart.ufAmountList || [], smooth: true, itemStyle: { color: '#10b981' } },
    { name: '3% threshold', type: 'line', data: chart.weight3pctList || [], lineStyle: { type: 'dashed', color: '#E6A23C' }, symbol: 'none' },
    { name: '5% threshold', type: 'line', data: chart.weight5pctList || [], lineStyle: { type: 'dashed', color: '#F56C6C' }, symbol: 'none' }
  ]);
}

function buildDailyGainOption(chart) {
  return {
    ...lineOption(chart.dateList, [
      { name: 'Average daily weight gain', type: 'line', data: chart.dailyWeightGainList || [], smooth: true, areaStyle: { opacity: 0.12 }, itemStyle: { color: '#8b5cf6' } }
    ]),
    yAxis: { type: 'value', name: 'kg/day' }
  };
}

function buildBpOption(chart) {
  const dates = chart.dateList || [];
  return {
    ...lineOption(dates, [
      { name: 'systolic', type: 'line', data: chart.systolicBpList || [], smooth: true, itemStyle: { color: '#ef4444' } },
      { name: 'diastolic', type: 'line', data: chart.diastolicBpList || [], smooth: true, itemStyle: { color: '#3b82f6' } },
      { name: 'Target systolic pressure', type: 'line', data: dates.map(() => 130), lineStyle: { type: 'dashed', color: '#67C23A' }, symbol: 'none' },
      { name: 'Target diastolic pressure', type: 'line', data: dates.map(() => 80), lineStyle: { type: 'dashed', color: '#67C23A' }, symbol: 'none' }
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
        { value: stats.tooMuchCount || 0, name: 'Excessive ultrafiltration', itemStyle: { color: '#ef4444' } },
        { value: stats.insufficientCount || 0, name: 'Insufficient ultrafiltration', itemStyle: { color: '#f59e0b' } },
        { value: stats.matchCount || 0, name: 'Ultrafiltration on target', itemStyle: { color: '#10b981' } }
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
      { name: 'Average interdialytic weight gain', type: 'bar', data: monthlyStats.map(m => m.avg_weight_gain == null ? null : Number(m.avg_weight_gain).toFixed(2)), itemStyle: { color: '#409EFF' } },
      { name: 'Average ultrafiltration volume', type: 'bar', data: monthlyStats.map(m => m.avg_uf_amount == null ? null : Number(m.avg_uf_amount).toFixed(2)), itemStyle: { color: '#67C23A' } }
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
