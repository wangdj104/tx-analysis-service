<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="Data Export" description="Export dialysis, blood pressure, nutrition, and other records as CSV files for analysis and archiving" eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ currentPatientId ? currentPatientId : 'Select a patient' }}</strong> · {{ currentPatientName }}</p>
        </WorkspacePageHeader>

        <div class="content-panel">
          <el-button class="execution-report-choice" :aria-expanded="showCareExecution" @click="showCareExecution=!showCareExecution">Care execution report · Current actions CSV / Period events CSV</el-button>
          <ExecutionReportPanel v-if="showCareExecution && currentPatientId" :patient-id="currentPatientId"/>
          <p v-else-if="showCareExecution" role="status">Select a patient first</p>
          <el-form v-if="!showCareExecution" :model="form" label-width="auto" class="report-export-form" ref="formRef" :rules="rules">
            <el-form-item label="Data type" prop="dataType">
              <el-select v-model="form.dataType" style="width: 100%">
                <el-option v-for="opt in dataTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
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
            <el-form-item label="Privacy">
              <el-checkbox class="export-privacy" v-model="form.masked">Mask phone numbers and identity numbers for portable export</el-checkbox>
            </el-form-item>
            <section class="export-scope" aria-live="polite">
              <strong>Export for：{{ currentPatientName || '—' }} · Record #{{ currentPatientId || '—' }}</strong>
              <p>{{ DATA_TYPE_LABELS[form.dataType] || '—' }} · Inclusive dates：{{ dateRange ? `${dateRange.from} – ${dateRange.to}` : 'Select a patient and date range first' }}</p>
              <p>{{ form.masked ? 'Phone and identity number masking is selected' : 'Masking is off: available original data will be included' }}</p>
              <p>Masking phone and identity numbers does not anonymize health data. The exported records may still identify a person.</p>
            </section>
            <p v-if="exportMessage" role="status" class="export-feedback">{{ exportMessage }}</p>
            <el-form-item class="report-export-actions">
              <el-button type="primary" @click="handleExport" :loading="exporting">
                <el-icon><Download /></el-icon>Export CSV
              </el-button>
            </el-form-item>
          </el-form>
        </div>
      </div>
    </el-main>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import ExecutionReportPanel from '@/components/care-plan/ExecutionReportPanel.vue';
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { Download } from '@element-plus/icons-vue';
import { exportDateRange } from '@/utils/exportPresentation';
import { captureAuthSession, isAuthSessionCurrent } from '@/utils/authSession';
import { exportCsv } from '@/api/dataExport.js';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { useMenuPermission } from '@/composables/useMenuPermission';

const { currentPatientId, currentPatientName } = useCurrentPatient();
const { hasMenu, hasMenuName } = useMenuPermission();
const showCareExecution = ref(false);
const exporting = ref(false);
const formRef = ref(null);

// based onRolePermissiondynamicbuilddatatypeselectitem
const dataTypeOptions = computed(() => {
  const options = [];

  // Dialysis Records: needneedDialysisMenuPermission
  if (hasMenu('/dialysis')) {
    options.push({ label: 'Dialysis Records', value: 'dialysis' });
  }
  // Blood Pressure Pattern Analysis
  if (hasMenuName('Blood Pressure Pattern Analysis')) {
    options.push({ label: 'Blood Pressure Pattern Analysis', value: 'bp_analysis' });
  }
  // Nutrition Diary
  if (hasMenuName('Nutrition Diary')) {
    options.push({ label: 'Nutrition Diary', value: 'nutrition' });
  }
  // Complication Tracking
  if (hasMenuName('Complication Tracking')) {
    options.push({ label: 'Complication records', value: 'complication' });
  }
  // Medication records: needneedMedicationmanagementPermission
  if (hasMenu('/medication')) {
    options.push({ label: 'Medication records', value: 'medication' });
  }
  // Blood GlucoseBlood Pressurerecord
  if (hasMenuName('Blood GlucoseBlood Pressurerecord')) {
    options.push({ label: 'Blood pressure and glucose records', value: 'bp_self_monitor' });
  }
  return options;
});

const DATA_TYPE_LABELS = {
  dialysis: 'Dialysis Records',
  bp_analysis: 'Blood Pressure Pattern Analysis',
  nutrition: 'Nutrition Diary',
  complication: 'Complication records',
  medication: 'Medication records',
  bp_self_monitor: 'Blood pressure and glucose records'
};

const form = reactive({
  dataType: '',
  timeType: 'month',
  timeValue: '',
  masked: true
});

// initializetimebased onOptionaltypeDefaultselectinNo. one
onMounted(() => {
  if (dataTypeOptions.value.length > 0) {
    form.dataType = dataTypeOptions.value[0].value;
  }
});

const dateRange = computed(() => exportDateRange(form.timeType, form.timeValue));
const exportMessage = ref('');
let exportEpoch = 0, disposed = false;
watch(() => [currentPatientId.value, form.dataType, form.timeType, form.timeValue, form.masked], () => {
  exportEpoch++; exporting.value = false; exportMessage.value = '';
}, { flush: 'sync' });
onUnmounted(() => { disposed = true; exportEpoch++; });

const rules = {
  dataType: [{ required: true, message: 'Select a data type', trigger: 'change' }],
  timeType: [{ required: true, message: 'Select a time dimension', trigger: 'change' }],
  timeValue: [{ required: true, message: 'Select a time range', trigger: 'change' }]
};

async function handleExport() {
  if (exporting.value) return;
  if (!currentPatientId.value) { ElMessage.warning('Select a patient first.'); return; }
  const epoch = ++exportEpoch, auth = captureAuthSession();
  const snapshot = { patientId: currentPatientId.value, ...form }, range = exportDateRange(snapshot.timeType, snapshot.timeValue);
  const current = () => !disposed && epoch === exportEpoch && snapshot.patientId === currentPatientId.value && isAuthSessionCurrent(auth);
  exporting.value = true; exportMessage.value = '';
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!current()) return;
    if (!range) { exportMessage.value = 'Select a valid date range.'; return; }
    const blob = await exportCsv(snapshot);
    if (!current()) return;
    const text = await blob.text();
    if (!current()) return;
    if (text.replace(/^\uFEFF/, '').trim().split(/\r?\n/).length < 2) { exportMessage.value = 'No records for this patient in the selected date range.'; return; }
    const url = window.URL.createObjectURL(blob);
    try {
      const link = document.createElement('a');
      link.href = url;
      link.download = `${snapshot.dataType}_${range.from}_${range.to}.csv`;
      link.click();
    } finally { window.URL.revokeObjectURL(url); }
    exportMessage.value = 'Data exported.';
  } catch (e) {
    if (current()) exportMessage.value = 'Export failed. Your selections are kept; please retry.';
  } finally { if (current()) exporting.value = false; }
}
</script>

<style scoped src="@/styles/module-layout.css"></style>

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

<style scoped>.export-scope{padding:16px;background:var(--care-50);border:1px solid var(--line);border-radius:10px;margin-bottom:16px;overflow-wrap:anywhere}.export-scope p{line-height:1.6;margin:8px 0}.export-feedback{padding:12px;border:1px solid var(--line)}</style>

<style scoped>
:deep(.export-privacy){max-width:100%;height:auto;align-items:flex-start;white-space:normal;line-height:1.5}
:deep(.export-privacy .el-checkbox__input){flex:0 0 auto;margin-top:4px}
:deep(.export-privacy .el-checkbox__label){min-width:0;white-space:normal;overflow-wrap:anywhere;line-height:1.5}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.execution-report-choice { display: flex; width: 100%; min-height: 52px; height: auto; justify-content: flex-start; margin-bottom: 24px; padding: 12px 16px; text-align: left; white-space: normal; line-height: 1.6; }
.report-export-form { max-width: 940px; }
.export-scope { border-left: 3px solid var(--care-600); padding: 18px 20px; }
.report-export-actions { margin-top: 24px; margin-bottom: 0; }
.report-export-actions :deep(.el-button) { min-height: 44px; }
@media (max-width: 640px) { .export-scope { padding: 16px; } .report-export-actions :deep(.el-button) { width: 100%; white-space: normal; height: auto; } }
</style>
