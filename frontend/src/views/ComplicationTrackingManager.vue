<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="Complication Tracking" description="Record dialysis complications and track their frequency and severity" eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ currentPatientId ? currentPatientId : 'Select a patient' }}</strong></p>
          <template #actions>
            <div class="right">
              <el-button type="primary" @click="showAddDialog">
                <el-icon><Plus /></el-icon>Add record
              </el-button>
            </div>
          </template>
        </WorkspacePageHeader>

        <!-- statisticsoverview -->
        <div v-if="stats" class="content-panel stats-overview">
          <el-row :gutter="16">
            <el-col :xs="12" :sm="6" :md="6">
              <el-statistic title="Total records" :value="stats.totalCount || 0" suffix="items" />
            </el-col>
            <el-col :xs="12" :sm="6" :md="6">
              <el-statistic title="Mild" :value="mildCount" suffix="times">
                <template #suffix><span class="stat-suffix mild">times</span></template>
              </el-statistic>
            </el-col>
            <el-col :xs="12" :sm="6" :md="6">
              <el-statistic title="Moderate" :value="moderateCount">
                <template #suffix><span class="stat-suffix moderate">times</span></template>
              </el-statistic>
            </el-col>
            <el-col :xs="12" :sm="6" :md="6">
              <el-statistic title="severe" :value="severeCount">
                <template #suffix><span class="stat-suffix severe">times</span></template>
              </el-statistic>
            </el-col>
          </el-row>

          <!-- typedistribution -->
          <div v-if="stats.typeCounts && stats.typeCounts.length" class="stats-distribution">
            <span class="distribution-label">Type distribution</span>
            <div class="stats-tag-wrap">
              <el-tag v-for="tc in stats.typeCounts" :key="tc.type" :type="typeTagType(tc.type)" size="small">
                {{ typeLabel(tc.type) }} · {{ tc.count }}
              </el-tag>
            </div>
          </div>
        </div>

        <!-- recordlist -->
        <div class="content-panel">
          <div class="toolbar">
            <div class="list-panel-title">
              <el-icon><Warning /></el-icon>
              <span>Complication records</span>
              <span v-if="records.length" class="list-count">{{ records.length }} items</span>
            </div>
            <el-button @click="loadData" :loading="loading">
              <el-icon><Refresh /></el-icon>Refresh
            </el-button>
          </div>

          <div class="table-wrap">
            <el-table :data="records" stripe class="app-data-table app-data-table--list" v-loading="loading" empty-text="NoneComplication records">
              <el-table-column prop="occurrenceDate" label="Date of occurrence" width="108" />
              <el-table-column prop="complicationType" label="type" width="120">
                <template #default="{ row }">
                  <el-tag :type="typeTagType(row.complicationType)" size="small">{{ typeLabel(row.complicationType) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="severity" label="Severity" width="100" align="center">
                <template #default="{ row }">
                  <el-tag :type="severityTagType(row.severity)" size="small">{{ severityLabel(row.severity) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="Related dialysis summary" min-width="160" show-overflow-tooltip>
                <template #default="{ row }">
                  <template v-if="row.relatedDialysisId && row.dialysisWeightGain != null">
                    <el-tag type="info" size="small">
                      weight gain{{ row.dialysisWeightGain }}kg | Blood Pressure{{ row.dialysisSystolicBp ?? '-' }}/{{ row.dialysisDiastolicBp ?? '-' }}
                    </el-tag>
                  </template>
                  <span v-else class="text-muted">-</span>
                </template>
              </el-table-column>
              <el-table-column prop="description" label="Description" min-width="180" show-overflow-tooltip />
              <el-table-column prop="treatmentMeasures" label="treatment measures" min-width="140" show-overflow-tooltip />
              <el-table-column prop="outcome" label="outcome" min-width="100" show-overflow-tooltip />
              <el-table-column label="Actions" width="120" align="center" fixed="right">
                <template #default="{ row }">
                  <div class="table-actions">
                    <el-button link type="primary" size="small" @click="showEditDialog(row)">Edit</el-button>
                    <el-popconfirm title="Confirm deletion?" @confirm="handleDelete(row.id)">
                      <template #reference>
                        <el-button link type="danger" size="small">Delete</el-button>
                      </template>
                    </el-popconfirm>
                  </div>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </div>
    </el-main>

    <!-- Add/Editcomplicationrecord -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? 'Edit complication record' : 'Add complication record'" :width="isMobile ? '94%' : '600px'" destroy-on-close>
      <el-form :model="form" label-width="110px" ref="formRef" :rules="rules">
        <el-form-item label="Related dialysis record">
          <el-select v-model="form.relatedDialysisId" filterable clearable placeholder="Select a dialysis record (optional)" style="width: 100%" @change="onDialysisSelect">
            <el-option v-for="d in dialysisOptions" :key="d.id" :label="`${d.recordDate} | weight gain${d.weightGain ?? '-'}kg | Blood Pressure${d.systolicBp ?? '-'}/${d.diastolicBp ?? '-'}`" :value="d.id" />
          </el-select>
        </el-form-item>
        <!-- relatedDialysisdataPreview -->
        <div v-if="linkedDialysisData" class="linked-dialysis-preview">
          <div class="linked-preview-title">Related dialysis data: </div>
          <div class="linked-preview-grid">
            <div><span class="muted">pre-dialysis</span> <strong>{{ linkedDialysisData.onWeight ?? '-' }}</strong> kg</div>
            <div><span class="muted">post-dialysis</span> <strong>{{ linkedDialysisData.offWeight ?? '-' }}</strong> kg</div>
            <div><span class="muted">weight gain</span> <strong class="accent">{{ linkedDialysisData.weightGain ?? '-' }}</strong> kg</div>
            <div><span class="muted">ultrafiltration</span> <strong>{{ linkedDialysisData.ufAmount ?? '-' }}</strong> kg</div>
            <div><span class="muted">Blood Pressure</span> <strong>{{ linkedDialysisData.systolicBp ?? '-' }}/{{ linkedDialysisData.diastolicBp ?? '-' }}</strong></div>
            <div><span class="muted">fluid removal</span> <el-tag :type="dehydrationTagType(linkedDialysisData.dehydrationStatus)" size="small">{{ dehydrationLabel(linkedDialysisData.dehydrationStatus) }}</el-tag></div>
          </div>
        </div>
        <el-form-item label="Date of occurrence" prop="occurrenceDate">
          <el-date-picker v-model="form.occurrenceDate" type="date" placeholder="Select a date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="Complication type" prop="complicationType">
              <el-select v-model="form.complicationType" placeholder="Select" style="width: 100%">
                <el-option label="infection" value="INFECTION" />
                <el-option label="Intradialytic hypotension" value="HYPOTENSION" />
                <el-option label="anemia" value="ANEMIA" />
                <el-option label="bone disease" value="BONE_DISEASE" />
                <el-option label="cardiovascular event" value="CARDIOVASCULAR" />
                <el-option label="Vascular access issue" value="VASCULAR_ACCESS_ISSUE" />
                <el-option label="Other" value="OTHER" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="Severity" prop="severity">
              <el-select v-model="form.severity" placeholder="Select" style="width: 100%">
                <el-option label="Mild" value="MILD" />
                <el-option label="Moderate" value="MODERATE" />
                <el-option label="severe" value="SEVERE" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="Description">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="Describe the complication" />
        </el-form-item>
        <el-form-item label="treatment measures">
          <el-input v-model="form.treatmentMeasures" type="textarea" :rows="2" placeholder="Describe the treatment measures taken" />
        </el-form-item>
        <el-form-item label="outcome/result">
          <el-input v-model="form.outcome" placeholder="Describe the outcome, for example: improved, stable, or hospitalization needed" />
        </el-form-item>
        <el-form-item label="Notes">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="Additional notes" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="primary" @click="handleSave">Save</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import { ref, reactive, computed, onMounted, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { Plus, Refresh, Warning } from '@element-plus/icons-vue';
import { listRecords, saveRecord, updateRecord, deleteRecord, getStats } from '@/api/complication.js';
import { listRecords as listDialysisRecords } from '@/api/dialysis.js';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { useMobile } from '@/composables/useMobile';

const { currentPatientId } = useCurrentPatient();
const { isMobile } = useMobile();
const records = ref([]);
const stats = ref(null);
const loading = ref(false);
const dialogVisible = ref(false);
const isEdit = ref(false);
const formRef = ref(null);
const dialysisOptions = ref([]);
const linkedDialysisData = ref(null);

const form = reactive({
  id: null, patientId: null, relatedDialysisId: null, complicationType: '', severity: '',
  occurrenceDate: '', description: '', treatmentMeasures: '', outcome: '', remark: ''
});

const rules = {
  occurrenceDate: [{ required: true, message: 'Select a date of occurrence', trigger: 'change' }],
  complicationType: [{ required: true, message: 'Select a complication type', trigger: 'change' }],
  severity: [{ required: true, message: 'Select a severity level', trigger: 'change' }]
};

const TYPE_MAP = {
  INFECTION: 'infection', HYPOTENSION: 'Intradialytic hypotension', ANEMIA: 'anemia',
  BONE_DISEASE: 'bone disease', CARDIOVASCULAR: 'cardiovascular event',
  VASCULAR_ACCESS_ISSUE: 'Vascular access issue', OTHER: 'Other'
};
const SEVERITY_MAP = { MILD: 'Mild', MODERATE: 'Moderate', SEVERE: 'severe' };

function typeLabel(v) { return TYPE_MAP[v] || v; }
function severityLabel(v) { return SEVERITY_MAP[v] || v; }
function typeTagType(v) {
  const m = { INFECTION: 'danger', HYPOTENSION: 'warning', CARDIOVASCULAR: 'danger', VASCULAR_ACCESS_ISSUE: 'warning' };
  return m[v] || 'info';
}
function severityTagType(v) {
  const m = { MILD: 'success', MODERATE: 'warning', SEVERE: 'danger' };
  return m[v] || 'info';
}
function dehydrationLabel(v) {
  const m = { TOO_MUCH: 'excessive', INSUFFICIENT: 'not enough', MATCH: 'match' };
  return m[v] || v || '-';
}
function dehydrationTagType(v) {
  const m = { TOO_MUCH: 'warning', INSUFFICIENT: 'danger', MATCH: 'success' };
  return m[v] || 'info';
}

// Severelevelstatistics (from  stats.severityCounts extract)
const mildCount = computed(() => {
  const item = stats.value?.severityCounts?.find(s => s.severity === 'MILD');
  return item?.count || 0;
});
const moderateCount = computed(() => {
  const item = stats.value?.severityCounts?.find(s => s.severity === 'MODERATE');
  return item?.count || 0;
});
const severeCount = computed(() => {
  const item = stats.value?.severityCounts?.find(s => s.severity === 'SEVERE');
  return item?.count || 0;
});

function onDialysisSelect(dialysisId) {
  if (!dialysisId) {
    linkedDialysisData.value = null;
    return;
  }
  const d = dialysisOptions.value.find(item => item.id === dialysisId);
  if (d) {
    linkedDialysisData.value = d;
    // AutomaticpopulateoccurDate (onlywhen be emptytime)
    if (!form.occurrenceDate) {
      form.occurrenceDate = d.recordDate;
    }
  }
}

async function loadData() {
  if (!currentPatientId.value) { records.value = []; stats.value = null; dialysisOptions.value = []; return; }
  loading.value = true;
  try {
    const res = await listRecords(currentPatientId.value);
    if (res.code === 200) records.value = res.data || [];
    const sRes = await getStats(currentPatientId.value);
    if (sRes.code === 200) stats.value = sRes.data;
    // loadDialysis Recordslistprovideselectdeviceuse
    const dRes = await listDialysisRecords(null, null, currentPatientId.value);
    if (dRes.code === 200) dialysisOptions.value = (dRes.data || []).sort((a, b) => (b.recordDate || '').localeCompare(a.recordDate || ''));
  } catch (e) { console.error(e); }
  finally { loading.value = false; }
}

function showAddDialog() {
  isEdit.value = false;
  Object.assign(form, {
    id: null, patientId: currentPatientId.value, relatedDialysisId: null, complicationType: '', severity: '',
    occurrenceDate: '', description: '', treatmentMeasures: '', outcome: '', remark: ''
  });
  linkedDialysisData.value = null;
  dialogVisible.value = true;
}

function showEditDialog(row) {
  isEdit.value = true;
  Object.assign(form, { ...row });
  // ifhas relatedDialysis Records, from row temporarytimefieldbuildPreviewdata
  if (row.relatedDialysisId && row.dialysisWeightGain != null) {
    linkedDialysisData.value = {
      onWeight: row.dialysisOnWeight,
      offWeight: row.dialysisOffWeight,
      weightGain: row.dialysisWeightGain,
      ufAmount: row.dialysisUfAmount,
      systolicBp: row.dialysisSystolicBp,
      diastolicBp: row.dialysisDiastolicBp,
      dehydrationStatus: row.dialysisDehydrationStatus
    };
  } else {
    linkedDialysisData.value = null;
  }
  dialogVisible.value = true;
}

async function handleSave() {
  try {
    await formRef.value.validate();
    form.patientId = currentPatientId.value;
    const res = isEdit.value ? await updateRecord(form) : await saveRecord(form);
    if (res.code === 200) {
      ElMessage.success(res.data || 'Saved successfully');
      dialogVisible.value = false;
      loadData();
    } else { ElMessage.error(res.msg || 'Failed to save'); }
  } catch (e) { console.error(e); }
}

async function handleDelete(id) {
  const res = await deleteRecord(id);
  if (res.code === 200) { ElMessage.success('Deleted successfully'); loadData(); }
  else { ElMessage.error(res.msg || 'Failed to delete'); }
}

watch(currentPatientId, () => { loadData(); });
onMounted(() => { loadData(); });
</script>

<style scoped src="@/styles/module-layout.css"></style>

<style scoped>
/* statisticsoverview */
.stats-overview {
  padding: 18px 24px;
}
.stats-overview :deep(.el-statistic__head) {
  font-size: 12px;
  color: var(--ink-500);
  font-weight: 600;
}
.stats-overview :deep(.el-statistic__content) {
  font-size: 15px;
  color: var(--ink-950);
  font-weight: 600;
}
.stat-suffix {
  font-size: 13px;
  color: var(--ink-500);
  margin-left: 2px;
}
.stat-suffix.mild { color: var(--success); }
.stat-suffix.moderate { color: var(--warning); }
.stat-suffix.severe { color: var(--danger); }

/* typedistribution */
.stats-distribution {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px dashed var(--line);
}
.distribution-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-700);
  flex-shrink: 0;
}
.stats-tag-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* relatedDialysisPreview */
.linked-dialysis-preview {
  margin: -8px 0 16px 0;
  padding: 12px 16px;
  background: var(--surface-subtle);
  border-radius: 8px;
  border: 1px solid var(--line);
}
.linked-preview-title {
  font-size: 12px;
  color: var(--ink-500);
  margin-bottom: 8px;
}
.linked-preview-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  font-size: 13px;
}
.linked-preview-grid .muted { color: var(--ink-500); }
.linked-preview-grid .accent { color: var(--care-700); }

@media (max-width: 768px) {
  .stats-overview :deep(.el-statistic__content) {
    font-size: 14px;
  }
  .stats-overview .el-col {
    margin-bottom: 12px;
  }
  .stats-distribution {
    flex-direction: column;
    align-items: flex-start;
  }
  .linked-dialysis-preview {
    margin-left: 0;
  }
  .linked-preview-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.stats-overview :deep(.el-statistic) { padding: 10px 0; }
.stats-overview :deep(.el-statistic__head) { font-size: 14px; }
.stats-distribution { display: flex; align-items: baseline; flex-wrap: wrap; gap: 12px; padding-top: 18px; border-top: 1px solid var(--line); }
.stats-tag-wrap { display: flex; flex-wrap: wrap; gap: 8px; }
.toolbar { align-items: center; justify-content: space-between; }
@media (max-width: 640px) { .stats-overview :deep(.el-statistic__number) { font-size: 24px; } }
</style>
