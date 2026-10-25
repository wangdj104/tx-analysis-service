<template>
  <el-container class="module-page nutrition-diary-page">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="营养日记" description="记录每日饮食和身体感受，跟踪营养健康变化。" eyebrow="健康照护 · 记录与管理">
          <p class="record-patient-context">档案编号 <strong>{{ currentPatientId ? currentPatientId : '请先选择患者' }}</strong> · {{ currentPatientName }}</p>
          <div class="nutrition-summary" aria-label="记录概览">
              <div class="summary-item">
                <span class="summary-label">记录数量</span>
                <strong>{{ records.length }}</strong>
              </div>
              <div class="summary-item">
                <span class="summary-label">最近体重</span>
                <strong>{{ latestWeightText }}</strong>
              </div>
              <div class="summary-item">
                <span class="summary-label">最近食欲</span>
                <strong>{{ latestAppetiteText }}</strong>
              </div>
            </div>
        </WorkspacePageHeader>
        <SpecialtyCarePlans :patient-id="currentPatientId" plan-type="NUTRITION" />

        <!-- entrypanel -->
        <div class="content-panel entry-panel">
          <div class="panel-head">
            <div class="list-panel-title">
              <el-icon><EditPen /></el-icon>
              <h2 ref="editorHeading" tabindex="-1" class="editor-heading">{{ editingId ? editRecordLabel : '新增记录' }}</h2>
            </div>
          </div>

          <p class="submission-patient">正在为 {{ currentPatientName || '当前患者' }} · 患者档案 #{{ currentPatientId || '—' }}</p>
          <el-form :model="form" label-position="top" ref="formRef" :rules="formRules" class="entry-form" :disabled="saving">
            <div class="form-grid form-grid--meta">
              <el-form-item label="记录日期" prop="recordDate">
                <el-date-picker v-model="form.recordDate" value-format="YYYY-MM-DD" :clearable="false" />
              </el-form-item>
              <el-form-item label="体重（kg）">
                <el-input-number v-model="form.bodyWeight" :precision="1" :min="20" :max="300" controls-position="right" />
              </el-form-item>
            </div>

            <div class="metric-grid">
              <section class="metric-section metric-section--appetite">
                <div class="metric-title">
                  <span class="metric-dot"></span>
                  <span>食欲</span>
                </div>
                <div class="field-grid field-grid--three">
                  <el-radio-group v-model="form.appetite" class="appetite-radio">
                    <el-radio-button value="GOOD">良好</el-radio-button>
                    <el-radio-button value="NORMAL">一般</el-radio-button>
                    <el-radio-button value="POOR">较差</el-radio-button>
                  </el-radio-group>
                </div>
              </section>

              <section class="metric-section metric-section--meals">
                <div class="metric-title">
                  <span class="metric-dot"></span>
                  <span>三餐情况</span>
                </div>
                <div class="field-grid field-grid--four">
                  <el-checkbox v-model="form.mealBreakfast" label="早餐" />
                  <el-checkbox v-model="form.mealLunch" label="午餐" />
                  <el-checkbox v-model="form.mealDinner" label="晚餐" />
                  <el-checkbox v-model="form.mealSnack" label="加餐" />
                </div>
              </section>
            </div>

            <div class="form-grid form-grid--meta" style="max-width: 640px;">
              <el-form-item label="液体摄入（ml）">
                <el-input-number v-model="form.fluidIntake" :min="0" :max="5000" :step="100" controls-position="right" />
              </el-form-item>
            </div>

            <section class="symptoms-section">
              <div class="metric-title">
                <span class="metric-dot metric-dot--symptom"></span>
                <span>症状标签</span>
                <span class="text-muted" style="font-size: 12px; font-weight: 400;">（可多选）</span>
              </div>
              <div class="symptom-tags">
                <el-check-tag
                  v-for="s in SYMPTOM_OPTIONS"
                  :key="s"
                  :checked="selectedSymptoms.includes(s)"
                  :disabled="saving"
                  @change="toggleSymptom(s)"
                >{{ s }}</el-check-tag>
              </div>
            </section>

            <el-form-item label="备注" class="remark-field">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" placeholder="可记录饮食详情和身体感受等。" />
            </el-form-item>

            <div class="form-actions">
              <el-button type="primary" @click="handleSave" :loading="saving">
                <el-icon><Check /></el-icon>{{ editingId ? '更新记录' : '保存记录' }}
              </el-button>
              <el-button v-if="editingId" @click="cancelEdit" :disabled="saving">取消编辑</el-button>
              <el-button v-else @click="resetForm" :disabled="saving">重置</el-button>
            </div>
          </el-form>
        </div>

        <!-- recordlist -->
        <div class="content-panel records-panel">
          <div class="toolbar records-toolbar">
            <div class="list-panel-title">
              <el-icon><TrendCharts /></el-icon>
              <span>每日记录</span>
              <span v-if="records.length" class="list-count">共 {{ records.length }} 条</span>
            </div>
            <div class="records-tools">
              <el-button @click="loadRecords" :loading="loading">
                <el-icon><Refresh /></el-icon>刷新
              </el-button>
            </div>
          </div>

          <div class="table-wrap">
            <el-table :data="records" stripe class="app-data-table app-data-table--list" v-loading="loading" empty-text="暂无每日记录">
              <el-table-column prop="recordDate" label="日期" width="112" />
              <el-table-column label="体重" width="90">
                <template #default="{ row }">
                  <span class="value-text">{{ row.bodyWeight ? row.bodyWeight + ' kg' : '-' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="食欲" width="90" align="center">
                <template #default="{ row }">
                  <el-tag :type="appetiteTagType(row.appetite)" size="small">{{ appetiteLabel(row.appetite) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="三餐" width="140">
                <template #default="{ row }">
                  <span class="meal-text">{{ mealsText(row) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="液体摄入" width="100">
                <template #default="{ row }">{{ row.fluidIntake === 0 || row.fluidIntake ? row.fluidIntake + ' ml' : '-' }}</template>
              </el-table-column>
              <el-table-column label="症状" min-width="120" show-overflow-tooltip>
                <template #default="{ row }">
                  <template v-if="row.symptoms">
                    <el-tag v-for="s in row.symptoms.split(',')" :key="s" size="small" type="warning" style="margin: 2px;">{{ s }}</el-tag>
                  </template>
                  <span v-else class="text-muted">-</span>
                </template>
              </el-table-column>
              <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
              <el-table-column label="操作" width="120" align="center" fixed="right">
                <template #default="{ row }">
                  <div class="table-actions">
                    <el-button link type="primary" size="small" :ref="node => setEditOpener(row.id, node)" @click="handleEdit(row, $event)" :disabled="saving">编辑</el-button>
                    <el-popconfirm title="确认删除这条记录吗？" @confirm="handleDelete(row)">
                      <template #reference>
                        <el-button link type="danger" size="small">删除</el-button>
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
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import SpecialtyCarePlans from '@/components/care-plan/SpecialtyCarePlans.vue'
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { Check, Refresh, EditPen, TrendCharts } from '@element-plus/icons-vue';
import { listDiaries, saveDiary, updateDiary, deleteDiary } from '@/api/nutritionDiary.js';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import { localDateKey } from '@/utils/familyHealth';

const { currentPatientId, currentPatientName } = useCurrentPatient();
const loading = ref(false);
const saving = ref(false);
const records = ref([]);
const editingId = ref(null);
const formRef = ref(null);
const editorHeading = ref(null);
const editRecordLabel = ref('');
const editOpeners = new Map();
let editOrigin = null;
function setEditOpener(id, node) {
  if (node) editOpeners.set(id, node.$el || node);
  else editOpeners.delete(id);
}
function focusEditor(context) {
  Promise.resolve().then(() => {
    if (!isCurrentContext(context) || !editingId.value) return;
    const heading = editorHeading.value;
    if (!heading?.isConnected) return;
    const behavior = typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth';
    heading.scrollIntoView?.({ behavior, block: 'start' });
    heading.focus?.({ preventScroll: true });
  });
}
async function restoreEditOrigin(origin, context) {
  await Promise.resolve();
  if (!origin || !isCurrentContext(context) || editingId.value) return;
  const target = editOpeners.get(origin.id) || origin.opener;
  if (!target?.isConnected || target.matches?.(':disabled') || target.closest?.('[hidden],[inert]')) return;
  if (typeof window !== 'undefined') window.scrollTo?.({ top: origin.scrollY, behavior: 'auto' });
  target.focus?.({ preventScroll: true });
}
async function cancelEdit() {
  if (saving.value) return;
  const origin = editOrigin;
  resetForm();
  await restoreEditOrigin(origin, captureContext());
}
const selectedSymptoms = ref([]);
let patientEpoch = 0;
let editorEpoch = 0;
let listRequest = 0;
let saveRequest = 0;
let disposed = false;

function captureContext() {
  return { patientId: currentPatientId.value, patientEpoch, editorEpoch };
}

function isCurrentContext(context, includeEditor = true) {
  return !disposed && !!context.patientId && context.patientId === currentPatientId.value
    && context.patientEpoch === patientEpoch && (!includeEditor || context.editorEpoch === editorEpoch);
}

function invalidateEditor() {
  editorEpoch++;
  saveRequest++;
  saving.value = false;
}

const SYMPTOM_OPTIONS = ['乏力', '水肿', '恶心', '瘙痒', '失眠', '食欲差', '腹胀', '肌肉痉挛'];

const form = reactive({
  recordDate: localDateKey(),
  bodyWeight: null,
  appetite: '',
  mealBreakfast: false,
  mealLunch: false,
  mealDinner: false,
  mealSnack: false,
  fluidIntake: null,
  symptoms: '',
  remark: ''
});

const formRules = {
  recordDate: [{ required: true, message: '请选择日期', trigger: 'change' }]
};

const latestWeightText = computed(() => {
  const row = records.value.find(r => r.bodyWeight);
  return row ? `${row.bodyWeight} kg` : '-';
});

const latestAppetiteText = computed(() => {
  const row = records.value.find(r => r.appetite);
  return row ? appetiteLabel(row.appetite) : '-';
});

const APPETITE_MAP = { GOOD: '良好', NORMAL: '一般', POOR: '较差' };
function appetiteLabel(v) { return APPETITE_MAP[v] || v || '-'; }
function appetiteTagType(v) {
  return { GOOD: 'success', NORMAL: 'info', POOR: 'danger' }[v] || 'info';
}

function mealsText(row) {
  const parts = [];
  if (row.mealBreakfast) parts.push('早');
  if (row.mealLunch) parts.push('中');
  if (row.mealDinner) parts.push('晚');
  if (row.mealSnack) parts.push('加餐');
  return parts.length ? parts.join(' ') : '-';
}

function toggleSymptom(name) {
  if (saving.value) return;
  const idx = selectedSymptoms.value.indexOf(name);
  if (idx >= 0) {
    selectedSymptoms.value.splice(idx, 1);
  } else {
    selectedSymptoms.value.push(name);
  }
  form.symptoms = selectedSymptoms.value.join(',');
}

function resetForm() {
  invalidateEditor();
  editingId.value = null;
  editRecordLabel.value = '';
  editOrigin = null;
  form.recordDate = localDateKey();
  form.bodyWeight = null;
  form.appetite = '';
  form.mealBreakfast = false;
  form.mealLunch = false;
  form.mealDinner = false;
  form.mealSnack = false;
  form.fluidIntake = null;
  form.symptoms = '';
  form.remark = '';
  selectedSymptoms.value = [];
  // Explicit defaults own the new draft; resetFields can restore the mounted day.
  formRef.value?.clearValidate?.();
}

async function loadRecords() {
  const request = ++listRequest;
  const context = captureContext();
  if (!context.patientId || disposed) { records.value = []; loading.value = false; return; }
  loading.value = true;
  try {
    const res = await listDiaries(context.patientId);
    if (request !== listRequest || !isCurrentContext(context, false)) return;
    if (res.code === 200) records.value = res.data || [];
    else ElMessage.error(res.msg || '加载记录失败');
  } catch (e) {
    if (request === listRequest && isCurrentContext(context, false)) ElMessage.error('加载记录失败');
  } finally { if (request === listRequest && isCurrentContext(context, false)) loading.value = false; }
}

async function handleSave() {
  if (saving.value || disposed) return;
  if (!currentPatientId.value) { ElMessage.warning('请先选择患者。'); return; }
  if (!formRef.value) return;
  const context = captureContext();
  const request = ++saveRequest;
  const isEdit = !!editingId.value;
  const data = { ...form, patientId: context.patientId, id: editingId.value || undefined };
  const isCurrentSave = () => request === saveRequest && isCurrentContext(context);
  saving.value = true;
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!isCurrentSave()) return;
    const res = isEdit ? await updateDiary(data) : await saveDiary(data);
    if (!isCurrentSave()) return;
    if (res.code === 200) {
      ElMessage.success(isEdit ? '更新成功' : '保存成功');
      const origin = editOrigin;
      resetForm();
      const focusContext = captureContext();
      await loadRecords();
      await restoreEditOrigin(origin, focusContext);
    } else {
      ElMessage.error(res.msg || '操作失败');
    }
  } catch (e) {
    if (isCurrentSave()) ElMessage.error('操作失败');
  } finally { if (isCurrentSave()) saving.value = false; }
}

function handleEdit(row, event) {
  if (saving.value || disposed || !currentPatientId.value || row.patientId !== currentPatientId.value) return;
  invalidateEditor();
  editingId.value = row.id;
  editOrigin = { id: row.id, opener: event?.currentTarget || editOpeners.get(row.id), scrollY: typeof window === 'undefined' ? 0 : window.scrollY };
  editRecordLabel.value = '编辑 ' + row.recordDate + (row.recordTime ? ' ' + row.recordTime : '');
  focusEditor(captureContext());
  Object.assign(form, {
    recordDate: row.recordDate,
    bodyWeight: row.bodyWeight,
    appetite: row.appetite || '',
    mealBreakfast: !!row.mealBreakfast,
    mealLunch: !!row.mealLunch,
    mealDinner: !!row.mealDinner,
    mealSnack: !!row.mealSnack,
    fluidIntake: row.fluidIntake,
    symptoms: row.symptoms || '',
    remark: row.remark || ''
  });
  selectedSymptoms.value = row.symptoms ? row.symptoms.split(',') : [];
}

async function handleDelete(row) {
  try {
    const res = await deleteDiary(row.id);
    if (res.code === 200) {
      ElMessage.success('删除成功');
      await loadRecords();
    }
  } catch (e) {
    ElMessage.error('删除失败');
  }
}

watch(currentPatientId, () => {
  patientEpoch++;
  listRequest++;
  records.value = [];
  editOpeners.clear();
  loading.value = false;
  resetForm();
  loadRecords();
}, { flush: 'sync' });

onMounted(() => { loadRecords(); });
onUnmounted(() => {
  disposed = true;
  editOpeners.clear();
  editOrigin = null;
  patientEpoch++;
  listRequest++;
  invalidateEditor();
});
</script>

<style scoped src="@/styles/module-layout.css"></style>
<style scoped>
.editor-heading { margin: 0; font-size: inherit; font-weight: 700; overflow-wrap: anywhere; }
.editor-heading:focus-visible { outline: 3px solid var(--care-600); outline-offset: 4px; }
.submission-patient { margin: 12px 20px 0; color: var(--ink-700); overflow-wrap: anywhere; }

.nutrition-diary-page {
  --diary-accent: var(--success);
  --diary-soft: var(--success-soft);
  --meal-accent: var(--info);
  --meal-soft: var(--info-soft);
}

.nutrition-diary-page .page-inner {
  max-width: 1400px;
}



.nutrition-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(108px, 1fr));
  gap: 10px;
  width: min(460px, 100%);
}

.summary-item {
  min-height: 62px;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: color-mix(in srgb, var(--paper) 76%, transparent);
}

.summary-label {
  display: block;
  margin-bottom: 6px;
  color: var(--ink-500);
  font-size: 12px;
  font-weight: 600;
}

.summary-item strong {
  color: var(--ink-950);
  font-size: 18px;
  line-height: 1.2;
}

.entry-panel,
.records-panel {
  padding: 0;
  overflow: hidden;
}

.panel-head,
.records-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--surface-subtle);
  background: linear-gradient(180deg, var(--surface-subtle) 0%, var(--paper) 100%);
}

.entry-form {
  padding: 18px 20px 20px;
}

.form-grid,
.field-grid,
.metric-grid {
  display: grid;
  gap: 14px;
}

.form-grid--meta {
  grid-template-columns: repeat(2, minmax(180px, 1fr));
  max-width: 640px;
  margin-bottom: 14px;
}

.metric-grid {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.metric-section {
  padding: 14px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
}

.metric-section--appetite {
  background: linear-gradient(180deg, var(--diary-soft), var(--paper) 54%);
}

.metric-section--meals {
  background: linear-gradient(180deg, var(--meal-soft), var(--paper) 54%);
}

.metric-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  color: var(--ink-950);
  font-size: 14px;
  font-weight: 700;
}

.metric-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--diary-accent);
}

.metric-dot--symptom {
  background: var(--warning);
}

.metric-section--meals .metric-dot {
  background: var(--meal-accent);
}

.field-grid--three {
  grid-template-columns: repeat(3, 1fr);
}

.field-grid--four {
  grid-template-columns: repeat(4, 1fr);
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.remark-field {
  margin-top: 14px;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 2px;
}

.records-tools {
  display: flex;
  align-items: center;
  gap: 10px;
}

.value-text {
  color: var(--ink-950);
  font-weight: 600;
}

.meal-text {
  color: var(--ink-800);
  font-weight: 500;
  font-size: 13px;
}

/* symptomlabelrange */
.symptoms-section {
  margin-top: 14px;
}

.symptom-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.symptom-tags :deep(.el-check-tag) {
  border-radius: 8px;
  padding: 6px 14px;
  font-size: 13px;
}

/* tablesingledeeplevelstyle */
:deep(.entry-form .el-form-item) {
  margin-bottom: 0;
}

:deep(.entry-form .el-form-item__label) {
  margin-bottom: 6px;
  color: var(--ink-700);
  font-size: 13px;
  font-weight: 700;
  line-height: 1.3;
}

:deep(.entry-form .el-input),
:deep(.entry-form .el-input-number),
:deep(.entry-form .el-select),
:deep(.entry-form .el-date-editor),
:deep(.entry-form .el-textarea) {
  width: 100%;
}

:deep(.entry-form .el-input__wrapper),
:deep(.entry-form .el-textarea__inner) {
  box-shadow: 0 0 0 1px var(--line-strong) inset;
}

@media (max-width: 980px) {
  .nutrition-summary,
  .metric-grid,
  .form-grid--meta {
    grid-template-columns: 1fr;
    width: 100%;
    max-width: none;
  }

  .field-grid--three {
    grid-template-columns: 1fr;
  }

  .panel-head,
  .records-toolbar,
  .form-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .records-tools {
    width: 100%;
  }
}

@media (max-width: 768px) {
  .summary-item strong {
    font-size: 16px;
  }
}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.nutrition-summary { width: 100%; max-width: 760px; margin-top: 18px; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0; }
.nutrition-summary .summary-item { border: 0; border-radius: 0; border-left: 1px solid var(--line); background: transparent; padding: 4px 18px; }
.nutrition-summary .summary-item:first-child { border-left: 0; padding-left: 0; }
.nutrition-summary .summary-label { font-size: 13px; }
.panel-head, .records-toolbar { flex-wrap: wrap; background: var(--paper); }
.panel-head .list-panel-title { font-size: 17px; }
@media (max-width: 640px) { .nutrition-summary { grid-template-columns: 1fr; gap: 12px; } .nutrition-summary .summary-item { border-left: 0; padding: 0; } }
</style>
