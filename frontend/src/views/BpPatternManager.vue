<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="Blood Pressure Pattern Analysis" description="Review blood pressure variability and its relationship with weight gain" eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ currentPatientId ? currentPatientId : 'Select a patient' }}</strong></p>
        </WorkspacePageHeader>

        <div class="content-panel">
          <div class="toolbar" style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px;">
            <div class="analysis-read-actions">
              <el-button type="primary" @click="handleAnalyze" :loading="analyzing">
                <el-icon><DataAnalysis /></el-icon>Run analysis
              </el-button>
              <el-button @click="loadData">
                <el-icon><Refresh /></el-icon>Refresh
              </el-button>
            </div>
            <TimeScopeFilter
              v-model:timeType="timeType"
              v-model:timeValue="timeValue"
              :stack="isMobile"
            />
          </div>

          <!-- latestanalysisresultoverview -->
          <div v-if="currentAnalysis" class="analysis-overview">
            <p>{{ timeTypeLabel(currentAnalysis.timeType) }} · {{ currentAnalysis.timeValue }}</p>
            <el-row :gutter="16">
              <el-col :xs="12" :sm="8" :md="4">
                <el-statistic v-if="currentAnalysis.avgSystolic != null" title="Average systolic pressure" :value="currentAnalysis.avgSystolic" :precision="1" suffix="mmHg" />
                <span v-else>Average systolic pressure · —</span>
              </el-col>
              <el-col :xs="12" :sm="8" :md="4">
                <el-statistic v-if="currentAnalysis.avgDiastolic != null" title="Average diastolic pressure" :value="currentAnalysis.avgDiastolic" :precision="1" suffix="mmHg" />
                <span v-else>Average diastolic pressure · —</span>
              </el-col>
              <el-col :xs="12" :sm="8" :md="4">
                <el-statistic v-if="currentAnalysis.stdDeviation != null" title="Systolic standard deviation" :value="currentAnalysis.stdDeviation" :precision="2">
                  <template #suffix>
                    <span v-if="currentAnalysis.stdDeviation > 15" style="color: var(--danger); font-size: 12px;"> (Elevated)</span>
                  </template>
                </el-statistic>
                <span v-else>Systolic standard deviation · —</span>
              </el-col>
              <el-col :xs="12" :sm="8" :md="4">
                <el-statistic v-if="currentAnalysis.highBpCount != null" title="High blood pressure (>140)" :value="currentAnalysis.highBpCount" :precision="0" suffix="times" />
                <span v-else>High blood pressure (>140) · —</span>
              </el-col>
              <el-col :xs="12" :sm="8" :md="4">
                <el-statistic v-if="currentAnalysis.lowBpCount != null" title="Low blood pressure (<90)" :value="currentAnalysis.lowBpCount" :precision="0" suffix="times" />
                <span v-else>Low blood pressure (&lt;90) · —</span>
              </el-col>
              <el-col :xs="12" :sm="8" :md="4">
                <el-statistic v-if="currentAnalysis.correlationWeightGainBp != null" title="Weight–blood pressure correlation" :value="currentAnalysis.correlationWeightGainBp" :precision="3" />
                <span v-else>Weight–blood pressure correlation · Unavailable</span>
              </el-col>
            </el-row>
            <el-alert v-if="currentAnalysis.analysisSummary" :title="currentAnalysis.analysisSummary" type="info" :closable="false" style="margin-top: 12px;" />
          </div>

          <!-- NonedataNotice -->
          <el-empty v-if="!currentAnalysis && !historyList.length" description="No analysis data. Select a time range and run the analysis." />

          <!-- Analysis history -->
          <div v-if="historyList.length" class="list-panel-head" style="margin: -20px -24px 12px; padding: 12px 16px;">
            <div class="list-panel-title">
              <el-icon><TrendCharts /></el-icon>
              <span>Analysis history</span>
              <span class="list-count">{{ historyList.length }} items</span>
            </div>
          </div>
          <el-table v-if="historyList.length" :data="historyList" stripe class="app-data-table">
            <el-table-column prop="analysisDate" label="Analysis date" width="108" />
            <el-table-column label="Time dimension" width="80">
              <template #default="{ row }">{{ timeTypeLabel(row.timeType) }}</template>
            </el-table-column>
            <el-table-column prop="timeValue" label="Period" width="100" />
            <el-table-column label="Average blood pressure" width="130">
              <template #default="{ row }">{{ row.avgSystolic ?? '-' }}/{{ row.avgDiastolic ?? '-' }} mmHg</template>
            </el-table-column>
            <el-table-column label="Variability (σ)" width="100">
              <template #default="{ row }">
                <span :style="row.stdDeviation > 15 ? 'color: #f56c6c; font-weight: 600;' : ''">{{ row.stdDeviation === 0 || row.stdDeviation ? row.stdDeviation : '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="Abnormal readings" width="130">
              <template #default="{ row }">
                <el-tag v-if="row.lowBpCount > 0" type="warning" size="small">Low: {{ row.lowBpCount }}</el-tag>
                <el-tag v-if="row.highBpCount > 0" type="danger" size="small" style="margin-left: 4px;">High: {{ row.highBpCount }}</el-tag>
                <span v-if="row.lowBpCount == null || row.highBpCount == null">—</span>
                <span v-if="row.lowBpCount === 0 && row.highBpCount === 0" style="color: var(--success);">Normal</span>
              </template>
            </el-table-column>
            <el-table-column prop="analysisSummary" label="Analysis summary" min-width="200" show-overflow-tooltip />
            <el-table-column label="Actions" width="120" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="showDetail(row)">Details</el-button>
                <el-popconfirm title="Confirm deletion?" @confirm="handleDelete(row.id)">
                  <template #reference><el-button link type="danger" size="small">Delete</el-button></template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </el-main>

    <!-- Detailsdialog -->
    <el-dialog v-model="detailVisible" title="Blood pressure pattern details" :width="isMobile ? '94%' : '640px'" destroy-on-close>
      <template v-if="detailRecord">
        <el-descriptions :column="isMobile ? 1 : 2" border size="default">
          <el-descriptions-item label="Analysis date">{{ detailRecord.analysisDate }}</el-descriptions-item>
          <el-descriptions-item label="Time dimension">{{ timeTypeLabel(detailRecord.timeType) }}</el-descriptions-item>
          <el-descriptions-item label="Time range">{{ detailRecord.timeValue }}</el-descriptions-item>
          <el-descriptions-item label="Average systolic pressure">{{ detailRecord.avgSystolic ?? '—' }} mmHg</el-descriptions-item>
          <el-descriptions-item label="Average diastolic pressure">{{ detailRecord.avgDiastolic ?? '—' }} mmHg</el-descriptions-item>
          <el-descriptions-item label="Systolic range">{{ detailRecord.minSystolic ?? '—' }}-{{ detailRecord.maxSystolic ?? '—' }} mmHg</el-descriptions-item>
          <el-descriptions-item label="Systolic standard deviation">
            <span :style="detailRecord.stdDeviation > 15 ? 'color: #f56c6c; font-weight: 600;' : ''">
              {{ detailRecord.stdDeviation ?? '—' }}
            </span>
            <span v-if="detailRecord.stdDeviation > 15" style="color: var(--danger); font-size: 12px;"> Elevated variability</span>
          </el-descriptions-item>
          <el-descriptions-item label="Average ultrafiltration volume">{{ detailRecord.avgUfAmount ?? '—' }} kg</el-descriptions-item>
          <el-descriptions-item label="Low blood pressure count(<90)">
            <span v-if="detailRecord.lowBpCount == null">—</span>
            <el-tag v-else :type="detailRecord.lowBpCount > 0 ? 'warning' : 'success'" size="small">{{ detailRecord.lowBpCount }} times</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="High blood pressure count(>140)">
            <span v-if="detailRecord.highBpCount == null">—</span>
            <el-tag v-else :type="detailRecord.highBpCount > 0 ? 'danger' : 'success'" size="small">{{ detailRecord.highBpCount }} times</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="Weight-gain and blood-pressure correlation">
            <span :style="correlationStyle(detailRecord.correlationWeightGainBp)">
              {{ detailRecord.correlationWeightGainBp ?? '—' }}
            </span>
          </el-descriptions-item>
        </el-descriptions>
        <div v-if="detailRecord.analysisSummary" style="margin-top: 16px; padding: 12px 16px; background: var(--surface-subtle); border-radius: 8px; border: 1px solid var(--line);">
          <p style="font-size: 13px; font-weight: 600; color: var(--ink-800); margin-bottom: 8px;">Analysis summary</p>
          <p style="font-size: 13px; color: var(--ink-500); line-height: 1.6;">{{ detailRecord.analysisSummary }}</p>
        </div>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import { ref, onMounted, onUnmounted, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { DataAnalysis, TrendCharts, Refresh } from '@element-plus/icons-vue';
import { analyzeBpPattern, listBpPatterns, deleteBpPattern } from '@/api/bpPattern.js';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { useMobile } from '@/composables/useMobile';
import TimeScopeFilter from '@/components/TimeScopeFilter.vue';

const { currentPatientId } = useCurrentPatient();
const { isMobile } = useMobile();
const timeType = ref('month');
const timeValue = ref('');
const analyzing = ref(false);
const currentAnalysis = ref(null);
const historyList = ref([]);
const detailVisible = ref(false);
const detailRecord = ref(null);
let patientEpoch = 0;
let analysisEpoch = 0;
let listRequest = 0;
let analysisRequest = 0;
let disposed = false;
const pendingDeletes = new Map();

function captureContext() {
  return { patientId: currentPatientId.value, patientEpoch, analysisEpoch, timeType: timeType.value, timeValue: timeValue.value };
}

function isCurrentContext(context, includeAnalysis = false) {
  return !disposed && !!context.patientId && context.patientId === currentPatientId.value
    && context.patientEpoch === patientEpoch && (!includeAnalysis || context.analysisEpoch === analysisEpoch);
}

function invalidateAnalysis() {
  analysisEpoch++;
  analysisRequest++;
  currentAnalysis.value = selectedAnalysis();
  analyzing.value = false;
}

function clearDetail() {
  detailVisible.value = false;
  detailRecord.value = null;
}

const TIME_TYPE_MAP = { month: 'by Month', week: 'by week', year: 'by Year' };
function timeTypeLabel(v) { return TIME_TYPE_MAP[v] || v; }

function correlationStyle(val) {
  if (!val) return '';
  const abs = Math.abs(val);
  if (abs >= 0.7) return 'color: #f56c6c; font-weight: 600;';
  if (abs >= 0.4) return 'color: #e6a23c; font-weight: 600;';
  return 'color: #67c23a;';
}

// 切换统计周期时只回显对应的分析，不拿其他周期的历史结果代替。
function selectedAnalysis() {
  if (!timeValue.value) return null;
  return historyList.value.find(row => row.timeType === timeType.value && row.timeValue === timeValue.value) ?? null;
}

async function loadData() {
  const request = ++listRequest;
  const context = captureContext();
  const isCurrentList = () => request === listRequest && isCurrentContext(context);
  if (!context.patientId || disposed) { historyList.value = []; currentAnalysis.value = null; return; }
  try {
    const res = await listBpPatterns(context.patientId);
    if (!isCurrentList()) return;
    if (res.code === 200) {
      historyList.value = res.data || [];
      currentAnalysis.value = selectedAnalysis();
    }
  } catch (e) { if (isCurrentList()) console.error(e); }
}

async function handleAnalyze() {
  if (analyzing.value || disposed) return;
  if (!currentPatientId.value) { ElMessage.warning('Select a patient first.'); return; }
  if (!timeValue.value) { ElMessage.warning('Select a time range'); return; }
  const context = captureContext();
  const request = ++analysisRequest;
  const isCurrentAnalysis = () => request === analysisRequest && isCurrentContext(context, true);
  analyzing.value = true;
  try {
    const res = await analyzeBpPattern(context.patientId, context.timeType, context.timeValue);
    if (!isCurrentAnalysis()) return;
    if (res.code === 200) {
      listRequest++;
      currentAnalysis.value = res.data;
      historyList.value = [res.data, ...historyList.value.filter(row => row.id !== res.data.id)];
      ElMessage.success('Analysis complete');
    }
    else ElMessage.error(res.msg || 'Analysis failed');
  } catch (e) { if (isCurrentAnalysis()) ElMessage.error('Analysis failed'); }
  finally { if (isCurrentAnalysis()) analyzing.value = false; }
}

function showDetail(row) {
  if (disposed || !currentPatientId.value || row.patientId !== currentPatientId.value) return;
  detailRecord.value = row;
  detailVisible.value = true;
}

async function handleDelete(id) {
  const row = historyList.value.find(item => item.id === id);
  if (disposed || !currentPatientId.value || !row || row.patientId !== currentPatientId.value || pendingDeletes.has(id)) return;
  const context = captureContext();
  const operation = {};
  pendingDeletes.set(id, operation);
  try {
    const res = await deleteBpPattern(id);
    if (!isCurrentContext(context)) return;
    if (res.code === 200) { ElMessage.success('Deleted successfully'); loadData(); }
    else ElMessage.error(res.msg || 'Failed to delete');
  } catch (e) { if (isCurrentContext(context)) ElMessage.error('Failed to delete'); }
  finally { if (pendingDeletes.get(id) === operation) pendingDeletes.delete(id); }
}

watch(currentPatientId, () => {
  patientEpoch++;
  listRequest++;
  pendingDeletes.clear();
  historyList.value = [];
  currentAnalysis.value = null;
  clearDetail();
  invalidateAnalysis();
  loadData();
}, { flush: 'sync' });
watch([timeType, timeValue], invalidateAnalysis, { flush: 'sync' });
watch(detailVisible, visible => { if (!visible) detailRecord.value = null; }, { flush: 'sync' });
onMounted(() => loadData());
onUnmounted(() => {
  disposed = true;
  patientEpoch++;
  listRequest++;
  pendingDeletes.clear();
  clearDetail();
  invalidateAnalysis();
});
</script>

<style scoped src="@/styles/module-layout.css"></style>

<style scoped>
.analysis-overview {
  margin-bottom: 20px;
}
.analysis-overview :deep(.el-statistic__content) {
  font-size: 20px;
}
@media (max-width: 768px) {
  .analysis-overview .el-col {
    margin-bottom: 12px;
  }
  .analysis-overview :deep(.el-statistic__content) {
    font-size: 18px;
  }
}
</style>

<style scoped>
.analysis-read-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  min-width: 0;
  max-width: 100%;
}
.analysis-read-actions > .el-button {
  margin-left: 0;
}
@media (max-width: 768px) {
  .analysis-read-actions {
    width: 100%;
  }
}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.analysis-read-actions { display: flex; flex-wrap: wrap; gap: 10px; }
.analysis-read-actions :deep(.el-button) { min-height: 44px; margin: 0; }
.analysis-overview { padding: 22px 0; margin-bottom: 20px; border-bottom: 1px solid var(--line); }
.analysis-overview :deep(.el-col) { padding-top: 10px; padding-bottom: 10px; }
.analysis-overview :deep(.el-statistic__head) { font-size: 14px; line-height: 1.6; }
@media (max-width: 640px) { .analysis-read-actions { width: 100%; } .analysis-read-actions :deep(.el-button) { flex: 1; } }
</style>
