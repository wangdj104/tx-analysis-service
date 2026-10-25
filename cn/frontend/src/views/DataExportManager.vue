<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  :heading-level="2" title="数据导出" description="将透析、血压、营养等数据导出为 CSV 文件，便于外部分析和归档。" eyebrow="健康照护 · 记录与管理">
          <p class="record-patient-context">档案编号 <strong>{{ currentPatientId ? currentPatientId : '请先选择患者' }}</strong> · {{ currentPatientName }}</p>
        </WorkspacePageHeader>

        <div class="content-panel">
          <el-button class="execution-report-choice" :aria-expanded="showCareExecution" @click="showCareExecution=!showCareExecution">照护执行报告 · 当前事项CSV / 期间事件CSV</el-button>
          <ExecutionReportPanel v-if="showCareExecution && currentPatientId" :patient-id="currentPatientId"/>
          <p v-else-if="showCareExecution" role="status">请先选择患者</p>
          <el-form v-if="!showCareExecution" :model="form" label-width="auto" class="report-export-form" ref="formRef" :rules="rules">
            <el-form-item label="数据类型" prop="dataType">
              <el-select v-model="form.dataType" style="width: 100%">
                <el-option v-for="opt in dataTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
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
            <el-form-item label="隐私保护">
              <el-checkbox class="export-privacy" v-model="form.masked">脱敏手机号和证件号码后导出</el-checkbox>
            </el-form-item>
            <section class="export-scope" aria-live="polite">
              <strong>导出对象：{{ currentPatientName || '—' }} · 档案 #{{ currentPatientId || '—' }}</strong>
              <p>{{ DATA_TYPE_LABELS[form.dataType] || '—' }} · 日期范围（含首尾）：{{ dateRange ? `${dateRange.from} – ${dateRange.to}` : '请先选择患者和日期范围' }}</p>
              <p>{{ form.masked ? '手机号和证件号码已选择脱敏' : '未选择脱敏：将包含原始可用数据' }}</p>
              <p>脱敏只屏蔽手机号和证件号码，健康数据仍可识别个人，不等同于匿名数据。</p>
            </section>
            <p v-if="exportMessage" role="status" class="export-feedback">{{ exportMessage }}</p>
            <el-form-item class="report-export-actions">
              <el-button type="primary" @click="handleExport" :loading="exporting">
                <el-icon><Download /></el-icon>导出 CSV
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

// based onRolePermissiondynamicbuild数据类型selectitem
const dataTypeOptions = computed(() => {
  const options = [];

  // Dialysis Records: needneedDialysisMenuPermission
  if (hasMenu('/dialysis')) {
    options.push({ label: '透析记录', value: 'dialysis' });
  }
  // Blood Pressure Pattern Analysis
  if (hasMenuName('血压模式分析') || hasMenuName('Blood Pressure Pattern Analysis')) {
    options.push({ label: '血压模式分析', value: 'bp_analysis' });
  }
  // Nutrition Diary
  if (hasMenuName('营养日记') || hasMenuName('Nutrition Diary')) {
    options.push({ label: '营养日记', value: 'nutrition' });
  }
  // Complication Tracking
  if (hasMenuName('并发症跟踪') || hasMenuName('Complication Tracking')) {
    options.push({ label: '并发症记录', value: 'complication' });
  }
  // medicationrecord: needneedMedicationmanagementPermission
  if (hasMenu('/medication')) {
    options.push({ label: '用药记录', value: 'medication' });
  }
  // Blood GlucoseBlood Pressurerecord
  if (hasMenuName('血压血糖记录') || hasMenuName('Blood GlucoseBlood Pressurerecord')) {
    options.push({ label: '血压血糖记录', value: 'bp_self_monitor' });
  }
  return options;
});

const DATA_TYPE_LABELS = {
  dialysis: '透析记录',
  bp_analysis: '血压模式分析',
  nutrition: '营养日记',
  complication: '并发症记录',
  medication: '用药记录',
  bp_self_monitor: '血压血糖记录'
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
  dataType: [{ required: true, message: '请选择数据类型', trigger: 'change' }],
  timeType: [{ required: true, message: '请选择时间维度', trigger: 'change' }],
  timeValue: [{ required: true, message: '请选择时间范围', trigger: 'change' }]
};

async function handleExport() {
  if (exporting.value) return;
  if (!currentPatientId.value) { ElMessage.warning('请先选择患者。'); return; }
  const epoch = ++exportEpoch, auth = captureAuthSession();
  const snapshot = { patientId: currentPatientId.value, ...form }, range = exportDateRange(snapshot.timeType, snapshot.timeValue);
  const current = () => !disposed && epoch === exportEpoch && snapshot.patientId === currentPatientId.value && isAuthSessionCurrent(auth);
  exporting.value = true; exportMessage.value = '';
  try {
    try { await formRef.value.validate(); } catch { return; }
    if (!current()) return;
    if (!range) { exportMessage.value = '请选择有效的日期范围。'; return; }
    const blob = await exportCsv(snapshot);
    if (!current()) return;
    const text = await blob.text();
    if (!current()) return;
    if (text.replace(/^\uFEFF/, '').trim().split(/\r?\n/).length < 2) { exportMessage.value = '此患者在所选日期范围内没有记录。'; return; }
    const url = window.URL.createObjectURL(blob);
    try {
      const link = document.createElement('a');
      link.href = url;
      link.download = `${snapshot.dataType}_${range.from}_${range.to}.csv`;
      link.click();
    } finally { window.URL.revokeObjectURL(url); }
    exportMessage.value = '数据已导出。';
  } catch (e) {
    if (current()) exportMessage.value = '导出失败，输入已保留，请重试。';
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
