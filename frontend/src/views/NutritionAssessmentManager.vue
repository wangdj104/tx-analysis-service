<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="Nutrition Assessment" description="Assess nutrition in dialysis patients and track SGA scores and biochemical trends" eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ currentPatientId ? currentPatientId : 'Select a patient' }}</strong></p>
          <template #actions>
            <div class="right">
              <el-button type="primary" @click="showAddDialog">
                <el-icon><Plus /></el-icon>Add assessment
              </el-button>
            </div>
          </template>
        </WorkspacePageHeader>
        <SpecialtyCarePlans :patient-id="currentPatientId" plan-type="NUTRITION" />

        <div class="content-panel">
          <!-- list -->
          <div class="toolbar">
            <div class="list-panel-title">
              <el-icon><FirstAidKit /></el-icon>
              <span>Assessment records</span>
              <span v-if="records.length" class="list-count">{{ records.length }} items</span>
            </div>
            <el-button @click="loadData" :loading="loading">
              <el-icon><Refresh /></el-icon>Refresh
            </el-button>
          </div>

          <el-table :data="records" stripe class="app-data-table" v-loading="loading">
            <el-table-column prop="assessmentDate" label="Assessment date" width="108" />
            <el-table-column label="Nutrition status" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.nutritionStatus)" size="small">{{ statusLabel(row.nutritionStatus) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sgaGrade" label="SGA grade" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="sgaTagType(row.sgaGrade)" size="small">{{ row.sgaGrade || '-' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sgaScore" label="SGA score" width="80" align="center" />
            <el-table-column prop="bmi" label="BMI" width="80" align="center" />
            <el-table-column prop="albumin" label="albumin" width="80">
              <template #default="{ row }">{{ row.albumin ? row.albumin + ' g/L' : '-' }}</template>
            </el-table-column>
            <el-table-column prop="preAlbumin" label="Prealbumin" width="90">
              <template #default="{ row }">{{ row.preAlbumin ? row.preAlbumin + ' mg/L' : '-' }}</template>
            </el-table-column>
            <el-table-column prop="supplementAdvice" label="Supplement advice" min-width="200" show-overflow-tooltip />
            <el-table-column label="Actions" width="120" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="showEditDialog(row)">Edit</el-button>
                <el-popconfirm title="Confirm deletion?" @confirm="handleDelete(row.id)">
                  <template #reference><el-button link type="danger" size="small">Delete</el-button></template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </el-main>

    <!-- Add/Editdialog -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? 'Edit nutrition assessment' : 'Add nutrition assessment'" :width="isMobile ? '92%' : '680px'" destroy-on-close>
      <el-form :disabled="formSaving" :model="form" label-width="110px" ref="formRef" :rules="rules">
        <el-form-item label="Assessment date" prop="assessmentDate">
          <el-date-picker v-model="form.assessmentDate" type="date" placeholder="Select a date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="8">
            <el-form-item label="Weight (kg)">
              <el-input-number v-model="form.bodyWeight" :precision="1" :min="0" :max="300" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="Height (cm)">
              <el-input-number v-model="form.height" :precision="1" :min="0" :max="250" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="BMI">
              <el-input v-model="form.bmi" disabled placeholder="Calculated automatically" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="12" :sm="6">
            <el-form-item label="SGA score">
              <el-input-number v-model="form.sgaScore" :min="1" :max="7" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="Albumin (g/L)">
              <el-input-number v-model="form.albumin" :precision="1" :min="0" :max="100" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="Prealbumin (mg/L)">
              <el-input-number v-model="form.preAlbumin" :precision="0" :min="0" :max="500" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="Fluid intake (ml)">
              <el-input-number v-model="form.fluidIntake" :min="0" :max="5000" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="12" :sm="6">
            <el-form-item label="Protein intake (g)">
              <el-input-number v-model="form.totalProteinIntake" :precision="1" :min="0" :max="200" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="Calorie intake (kcal)">
              <el-input-number v-model="form.dailyCalorieIntake" :precision="0" :min="0" :max="5000" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="Potassium intake (mg)">
              <el-input-number v-model="form.dailyPotassiumIntake" :precision="0" :min="0" :max="5000" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="Phosphorus intake (mg)">
              <el-input-number v-model="form.dailyPhosphorusIntake" :precision="0" :min="0" :max="5000" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="Notes">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="Additional notes" />
        </el-form-item>

        <!-- pre-calculateresult -->
        <div v-if="previewResult" class="preview-result">
          <p class="preview-title">Calculation preview</p>
          <el-row :gutter="16">
            <el-col :xs="24" :sm="8">
              <span class="preview-label">BMI: </span>
              <span class="preview-value">{{ previewResult.bmi || '-' }}</span>
            </el-col>
            <el-col :xs="24" :sm="8">
              <span class="preview-label">Nutrition status: </span>
              <el-tag :type="statusTagType(previewResult.nutritionStatus)" size="small">{{ statusLabel(previewResult.nutritionStatus) }}</el-tag>
            </el-col>
            <el-col :xs="24" :sm="8">
              <span class="preview-label">SGA grade: </span>
              <el-tag :type="sgaTagType(previewResult.sgaGrade)" size="small">{{ previewResult.sgaGrade || '-' }}</el-tag>
            </el-col>
          </el-row>
          <p v-if="previewResult.supplementAdvice" class="preview-advice">{{ previewResult.supplementAdvice }}</p>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="info" @click="handlePreview" :disabled="formSaving" :loading="previewLoading">Preview calculation</el-button>
        <el-button type="primary" @click="handleSave" :loading="saving">Save</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import SpecialtyCarePlans from '@/components/care-plan/SpecialtyCarePlans.vue'
import { ref, reactive, onMounted, onUnmounted, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { Plus, Refresh, FirstAidKit } from '@element-plus/icons-vue';
import { listAssessments, saveAssessment, calculateNutrition, deleteAssessment } from '@/api/nutrition.js';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { useMobile } from '@/composables/useMobile';

const { currentPatientId } = useCurrentPatient();
const { isMobile } = useMobile();
const records = ref([]);
const loading = ref(false);
const dialogVisible = ref(false);
const isEdit = ref(false);
const saving = ref(false);
const formSaving = ref(false);
const previewLoading = ref(false);
const previewResult = ref(null);
const formRef = ref(null);

let dialogEpoch = 0;
let listRequest = 0;
let previewRequest = 0;

function emptyForm(patientId = null) {
  return {
    id: null, patientId, assessmentDate: '',
    bodyWeight: null, height: null, bmi: null,
    sgaScore: null, sgaGrade: null,
    albumin: null, preAlbumin: null,
    totalProteinIntake: null, dailyCalorieIntake: null,
    dailyPotassiumIntake: null, dailyPhosphorusIntake: null,
    fluidIntake: null,
    nutritionStatus: null, supplementAdvice: null, remark: ''
  };
}
const form = reactive(emptyForm());

const rules = {
  assessmentDate: [{ required: true, message: 'Select an assessment date', trigger: 'change' }]
};

const STATUS_MAP = { GOOD: 'Good', AT_RISK: 'At risk', DEFICIENT: 'deficient' };
const SGA_MAP = { A: 'Good', B: 'Mild to moderate malnutrition', C: 'Severe malnutrition' };

function statusLabel(v) { return STATUS_MAP[v] || v; }
function statusTagType(v) { return { GOOD: 'success', AT_RISK: 'warning', DEFICIENT: 'danger' }[v] || 'info'; }
function sgaTagType(v) { return { A: 'success', B: 'warning', C: 'danger' }[v] || 'info'; }

function invalidateDialog() {
  formSaving.value = false;
  dialogEpoch++;
  previewRequest++;
  previewResult.value = null;
  previewLoading.value = false;
}

function isCurrentDraft(epoch, patientId) {
  return epoch === dialogEpoch && dialogVisible.value && !!patientId
    && patientId === currentPatientId.value && patientId === form.patientId;
}

function matchesForm(snapshot) {
  return Object.keys(snapshot).every(key => snapshot[key] === form[key]);
}

async function loadData() {
  const request = ++listRequest;
  const patientId = currentPatientId.value;
  if (!patientId) { records.value = []; loading.value = false; return; }
  loading.value = true;
  try {
    const res = await listAssessments(patientId);
    if (request !== listRequest || patientId !== currentPatientId.value) return;
    if (res.code === 200) records.value = res.data || [];
  } catch (e) { if (request === listRequest) console.error(e); }
  finally { if (request === listRequest) loading.value = false; }
}

function showAddDialog() {
  if (!currentPatientId.value) { ElMessage.warning('Select a patient first.'); return; }
  invalidateDialog();
  isEdit.value = false;
  Object.assign(form, emptyForm(currentPatientId.value));
  dialogVisible.value = true;
}

function showEditDialog(row) {
  if (!currentPatientId.value || row.patientId !== currentPatientId.value) {
    ElMessage.warning('The patient changed. Select the assessment again.');
    return;
  }
  invalidateDialog();
  isEdit.value = true;
  Object.assign(form, emptyForm(), row);
  dialogVisible.value = true;
}

async function handlePreview() {
  if (formSaving.value) return;
  const epoch = dialogEpoch, patientId = form.patientId;
  if (!isCurrentDraft(epoch, patientId)) return;
  const request = ++previewRequest;
  const snapshot = { ...form };
  previewLoading.value = true;
  try {
    const res = await calculateNutrition(snapshot);
    if (!isCurrentDraft(epoch, patientId) || request !== previewRequest || !matchesForm(snapshot)) return;
    if (res.code === 200) {
      previewResult.value = res.data;
      form.bmi = res.data.bmi;
      form.nutritionStatus = res.data.nutritionStatus;
      form.sgaGrade = res.data.sgaGrade;
      form.supplementAdvice = res.data.supplementAdvice;
    }
  } catch (e) {
    if (isCurrentDraft(epoch, patientId) && request === previewRequest && matchesForm(snapshot)) ElMessage.error('Calculation failed');
  } finally { if (request === previewRequest) previewLoading.value = false; }
}

async function handleSave() {
  const epoch = dialogEpoch, patientId = form.patientId;
  if (saving.value || !isCurrentDraft(epoch, patientId) || !formRef.value) return;
  const snapshot = { ...form };
  saving.value = true;
  formSaving.value = true;
  previewRequest++;
  previewLoading.value = false;
  try {
    try { await formRef.value.validate(); } catch { return; }
    // Validation and network responses may finish after inputs have changed.
    if (!isCurrentDraft(epoch, patientId) || !matchesForm(snapshot)) return;
    const res = await saveAssessment(snapshot);
    if (!isCurrentDraft(epoch, patientId) || !matchesForm(snapshot)) return;
    if (res.code === 200) {
      ElMessage.success('Saved successfully');
      dialogVisible.value = false;
      loadData();
    } else { ElMessage.error(res.msg || 'Failed to save'); }
  } catch (e) { if (isCurrentDraft(epoch, patientId) && matchesForm(snapshot)) ElMessage.error('Failed to save'); }
  finally {
    saving.value = false;
    if (epoch === dialogEpoch) formSaving.value = false;
  }
}

async function handleDelete(id) {
  try {
    const res = await deleteAssessment(id);
    if (res.code === 200) { ElMessage.success('Deleted successfully'); loadData(); }
    else { ElMessage.error(res.msg || 'Failed to delete'); }
  } catch (e) { ElMessage.error('Failed to delete'); }
}

watch(dialogVisible, visible => {
  if (!visible) invalidateDialog();
}, { flush: 'sync' });

watch(currentPatientId, () => {
  invalidateDialog();
  dialogVisible.value = false;
  isEdit.value = false;
  Object.assign(form, emptyForm());
  records.value = [];
  loadData();
}, { flush: 'sync' });
onMounted(() => loadData());
onUnmounted(() => {
  listRequest++;
  invalidateDialog();
});
</script>

<style scoped src="@/styles/module-layout.css"></style>

<style scoped>
.preview-result {
  padding: 12px 16px;
  background: var(--surface-subtle);
  border-radius: 8px;
  border: 1px solid var(--line);
  margin-top: 8px;
}
.preview-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-800);
  margin-bottom: 8px;
}
.preview-label {
  font-size: 13px;
  color: var(--ink-500);
}
.preview-value {
  font-weight: 600;
}
.preview-advice {
  font-size: 13px;
  color: var(--ink-500);
  margin-top: 8px;
}
@media (max-width: 768px) {
  .preview-result .el-col {
    margin-bottom: 8px;
  }
}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.toolbar { align-items: center; justify-content: space-between; }
.toolbar :deep(.el-button) { min-height: 44px; }
.list-panel-title { min-width: 0; flex-wrap: wrap; row-gap: 6px; }
@media (max-width: 640px) { .toolbar { align-items: flex-start; gap: 12px; } .toolbar :deep(.el-button) { margin: 0; } }
</style>
