<template>
  <el-container class="module-page dialysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader  title="患者管理" description="维护患者基本信息，方便在各功能模块中快速选择。" eyebrow="健康照护 · 记录与管理">
        <template #actions><el-button type="primary" @click="showAddDialog">
              <el-icon><Plus /></el-icon>新增患者
            </el-button></template>
        </WorkspacePageHeader>
        <div class="content-panel">
          <div class="toolbar">

            <el-button @click="showSensitive = !showSensitive">{{ showSensitive ? '隐藏敏感信息' : '显示敏感信息' }}</el-button>
          </div>
          <el-table :data="displayPatients" stripe class="app-data-table">
            <el-table-column v-if="patientColVisible('name')" prop="name" label="姓名" min-width="96" />
            <el-table-column v-if="patientColVisible('gender')" prop="gender" label="性别" width="72" align="center">
              <template #default="{ row }">
                <span v-if="row.gender === 'MALE'">男</span>
                <span v-else-if="row.gender === 'FEMALE'">女</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column v-if="patientColVisible('birthDate')" prop="birthDate" label="出生日期" width="108" />
            <el-table-column v-if="patientColVisible('phone')" prop="phone" label="电话" min-width="112" />
            <el-table-column v-if="patientColVisible('idCard')" prop="idCard" label="身份证号" min-width="148" show-overflow-tooltip />
            <el-table-column v-if="patientColVisible('address')" prop="address" label="地址" min-width="140" show-overflow-tooltip />
            <el-table-column v-if="patientColVisible('status')" prop="status" label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.status === 1" type="success" size="small">正常</el-tag>
                <el-tag v-else type="danger" size="small">停用</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="148" align="center" fixed="right">
              <template #header>
                <TableActionHeader v-model="patientVisibleCols" :columns="PATIENT_COLUMN_DEFS" @reset="resetPatientColumns" />
              </template>
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="showEditDialog(row)">编辑</el-button>
                <el-button link type="success" size="small" @click="showClinicalDialog(row)">临床信息</el-button>
                <el-button v-if="nurseAssignmentEnabled" class="nurse-assignment-entry" link type="primary" size="small" @click="nurseAssignmentPatient=row">分配护理人员</el-button>
                <el-popconfirm title="确认删除吗？" @confirm="handleDelete(row.id)">
                  <template #reference>
                    <el-button link type="danger" size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </el-main>

    <el-dialog :model-value="!!nurseAssignmentPatient" @update:model-value="value=>{if(!value)nurseAssignmentPatient=null}" title="护理团队分配" width="min(640px,94vw)" destroy-on-close><MeasurementNurseAssignments v-if="nurseAssignmentPatient" :patient-id="nurseAssignmentPatient.id" /><NurseAssignments v-if="nurseAssignmentPatient" :patient-id="nurseAssignmentPatient.id" /></el-dialog>
    <!-- clinicalinformationdialog -->
    <el-dialog v-model="clinicalDialogVisible" title="患者临床信息" width="min(640px, 94vw)" destroy-on-close>
      <p class="clinical-patient-context">当前患者: {{ clinicalPatientName || clinicalPatientId }}</p>
      <el-alert v-if="clinicalError" :title="clinicalError" type="error" :closable="false" show-icon />
      <el-form v-loading="clinicalLoading" :disabled="clinicalLoading || !clinicalReady || clinicalFormSaving" :model="clinicalForm" label-width="120px" ref="clinicalFormRef">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="透析类型">
              <el-select v-model="clinicalForm.dialysisType" placeholder="选择透析类型" style="width: 100%">
                <el-option label="血液透析（HD）" value="HD" />
                <el-option label="腹膜透析（PD）" value="PD" />
                <el-option label="CRRT" value="CRRT" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="开始透析日期">
              <el-date-picker v-model="clinicalForm.dialysisStartDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="血管通路">
              <el-select v-model="clinicalForm.vascularAccess" placeholder="请选择" style="width: 100%">
                <el-option label="动静脉内瘘（AVF）" value="AVF" />
                <el-option label="人工血管内瘘（AVG）" value="AVG" />
                <el-option label="中心静脉导管（CATH）" value="CATH" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="目标干体重（kg）">
              <el-input-number v-model="clinicalForm.targetDryWeight" :precision="2" :min="20" :max="200" :step="0.1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="原发病 / 主要诊断">
          <el-input v-model="clinicalForm.primaryDiagnosis" placeholder="例如：慢性肾小球肾炎、糖尿病肾病等" />
        </el-form-item>
        <el-form-item label="药物过敏史">
          <el-input v-model="clinicalForm.allergyDrugs" type="textarea" :rows="2" placeholder="过敏药物清单" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="每日液体上限（mL）">
              <el-input-number v-model="clinicalForm.fluidLimitMl" :min="0" :max="5000" :step="100" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="clinicalForm.remark" type="textarea" :rows="2" placeholder="备注信息" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="clinicalDialogVisible = false">取消</el-button>
        <el-button v-if="clinicalError" @click="showClinicalDialog({ id: clinicalPatientId, name: clinicalPatientName })">重试</el-button>
        <el-button type="primary" :loading="clinicalSaving" :disabled="clinicalLoading || !clinicalReady" @click="handleSaveClinical">保存</el-button>
      </template>
    </el-dialog>

    <!-- Add/EditPatient -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑患者' : '新增患者'" width="min(600px, 94vw)" destroy-on-close>
      <el-form :disabled="profileSaving" :model="form" label-width="100px" :rules="rules" ref="formRef">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" placeholder="请输入姓名" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="性别">
              <el-select v-model="form.gender" placeholder="请选择" style="width: 100%">
                <el-option label="男" value="MALE" />
                <el-option label="女" value="FEMALE" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="出生日期">
              <el-date-picker v-model="form.birthDate" type="date" placeholder="选择日期" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="手机号码">
              <el-input v-model="form.phone" placeholder="请输入手机号码" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="身份证号">
          <el-input v-model="form.idCard" placeholder="请输入身份证号" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="form.address" placeholder="请输入地址" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="紧急联系人">
              <el-input v-model="form.emergencyContact" placeholder="紧急联系人姓名" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="紧急联系电话">
              <el-input v-model="form.emergencyPhone" placeholder="紧急联系人电话" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="既往病史">
          <el-input v-model="form.medicalHistory" type="textarea" :rows="2" placeholder="简要记录既往病史" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="备注信息" />
        </el-form-item>
        <el-form-item label="专病角色">
          <el-select v-model="form.specialtyRoleIds" multiple filterable clearable :loading="specialtyLoading" :disabled="profileSaving || specialtyLoading || !specialtyReady" placeholder="可选择多个专病角色；留空为普通患者" style="width:100%">
            <el-option v-for="role in specialtyRoles" :key="role.id" :label="role.roleName" :value="role.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="profileSaving" :disabled="profileSaving || specialtyLoading || !specialtyReady" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { getPatientList, savePatient, updatePatient, deletePatient, getSpecialtyRoles, getPatientSpecialtyRoles } from '@/api/patient.js';
import { getClinicalByPatient, saveClinical } from '@/api/patientClinical.js';
import TableActionHeader from '@/components/TableActionHeader.vue';
import { useTableColumns } from '@/composables/useTableColumns';
import NurseAssignments from '@/components/care-plan/NurseAssignments.vue';
import MeasurementNurseAssignments from '@/components/alert-workflow/NurseAssignments.vue';
import { capabilities as getAlertWorkflowCapabilities } from '@/api/alertWorkflow';
import { getCarePlanCapabilities } from '@/api/carePlan';
import { captureAuthSession, isAuthSessionCurrent } from '@/utils/authSession';
import { localizeSpecialtyRole } from '@/utils/specialtyRoleLabels';

const PATIENT_COLUMN_DEFS = [
  { key: 'name', label: '姓名' },
  { key: 'gender', label: '性别' },
  { key: 'birthDate', label: '出生日期', default: false },
  { key: 'phone', label: '电话' },
  { key: 'idCard', label: '身份证号', default: false },
  { key: 'address', label: '地址', default: false },
  { key: 'status', label: '状态' }
];
const { visibleKeys: patientVisibleCols, isVisible: patientColVisible, resetColumns: resetPatientColumns } =
  useTableColumns('patient-list', PATIENT_COLUMN_DEFS);

const nurseAssignmentPatient=ref(null),nurseAssignmentEnabled=ref(false);
onMounted(async()=>{const auth=captureAuthSession(),actor=localStorage.getItem('userId');try{const roles=JSON.parse(localStorage.getItem('userRoleCodes')||'[]');if(!roles.includes('admin'))return;const results=await Promise.allSettled([getCarePlanCapabilities({expectedAuth:{...auth,actorId:actor}}),getAlertWorkflowCapabilities(null,{expectedAuth:{...auth,actorId:actor}})]);if(isAuthSessionCurrent(auth)&&actor===localStorage.getItem('userId'))nurseAssignmentEnabled.value=results.some(result=>result.status==='fulfilled'&&result.value.data?.enabled===true)}catch{nurseAssignmentEnabled.value=false}});
const patients = ref([]);
const showSensitive = ref(false);
const displayPatients = computed(() => showSensitive.value ? patients.value : patients.value.map(item => ({
  ...item,
  phone: item.phone && item.phone.length >= 7 ? `${item.phone.slice(0,3)}****${item.phone.slice(-4)}` : item.phone,
  idCard: item.idCard && item.idCard.length >= 8 ? `${item.idCard.slice(0,3)}***********${item.idCard.slice(-4)}` : item.idCard,
  address: item.address && item.address.length > 6 ? `${item.address.slice(0,6)}***` : item.address
})));
const dialogVisible = ref(false);
const isEdit = ref(false);
const formRef = ref(null);
const specialtyRoles = ref([]);
const catalogLoading = ref(false), catalogReady = ref(false);
const selectedRolesLoading = ref(false), selectedRolesReady = ref(false);
const specialtyLoading = computed(() => catalogLoading.value || selectedRolesLoading.value);
const specialtyReady = computed(() => catalogReady.value && selectedRolesReady.value);
const profileSaving = ref(false);
let profileEpoch = 0, catalogRequest = 0, profileUnmounted = false;

function invalidateProfileDialog() {
  profileEpoch++;
  catalogRequest++;
  catalogLoading.value = false;
  selectedRolesLoading.value = false;
  selectedRolesReady.value = false;
  profileSaving.value = false;
}

function isCurrentProfile(epoch) {
  return !profileUnmounted && dialogVisible.value && epoch === profileEpoch;
}

async function loadSpecialtyRoles(epoch = profileEpoch) {
  const request = ++catalogRequest;
  const isCurrent = () => !profileUnmounted && epoch === profileEpoch && request === catalogRequest;
  catalogLoading.value = true;
  catalogReady.value = false;
  try {
    const res = await getSpecialtyRoles();
    if (!isCurrent()) return;
    if (res.code !== 200 || !Array.isArray(res.data)) throw new Error('Specialty roles unavailable');
    specialtyRoles.value = res.data.map(localizeSpecialtyRole);
    catalogReady.value = true;
  } catch {
    if (isCurrent()) ElMessage.error('专病角色加载失败，请重试。');
  } finally {
    if (isCurrent()) catalogLoading.value = false;
  }
}

async function loadPatientSpecialties(epoch, patientId) {
  selectedRolesLoading.value = true;
  selectedRolesReady.value = false;
  try {
    const res = await getPatientSpecialtyRoles(patientId);
    if (!isCurrentProfile(epoch)) return;
    if (res.code !== 200 || !Array.isArray(res.data)) throw new Error('Patient specialty roles unavailable');
    form.specialtyRoleIds = [...res.data];
    selectedRolesReady.value = true;
  } catch {
    if (isCurrentProfile(epoch)) ElMessage.error('专病角色加载失败，请重新打开患者资料。');
  } finally {
    if (isCurrentProfile(epoch)) selectedRolesLoading.value = false;
  }
}

watch(dialogVisible, visible => { if (!visible) invalidateProfileDialog(); }, { flush: 'sync' });
onUnmounted(() => { profileUnmounted = true; invalidateProfileDialog(); });

const form = reactive({
  id: null, name: '', gender: '', birthDate: '', phone: '', idCard: '',
  address: '', emergencyContact: '', emergencyPhone: '', medicalHistory: '',
  remark: '', status: 1, specialtyRoleIds: []
});

const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
};

// ---- clinicalinformation ----
const clinicalDialogVisible = ref(false);
const clinicalFormRef = ref(null);
const clinicalPatientId = ref(null);
const clinicalPatientName = ref('');
const clinicalLoading = ref(false), clinicalReady = ref(false), clinicalSaving = ref(false), clinicalFormSaving = ref(false);
const clinicalError = ref('');
let clinicalEpoch = 0;
const clinicalForm = reactive({
  id: null, patientId: null, dialysisType: '', dialysisStartDate: '', vascularAccess: '',
  primaryDiagnosis: '', allergyDrugs: '', targetDryWeight: null, fluidLimitMl: null, remark: ''
});

function invalidateClinicalDialog() {
  clinicalEpoch++;
  clinicalLoading.value = false;
  clinicalReady.value = false;
  clinicalFormSaving.value = false;
}

function isCurrentClinical(epoch, patientId) {
  return clinicalDialogVisible.value && epoch === clinicalEpoch && patientId === clinicalPatientId.value;
}

async function showClinicalDialog(row) {
  if (!row?.id) return;
  invalidateClinicalDialog();
  const epoch = clinicalEpoch, patientId = row.id;
  clinicalPatientId.value = patientId;
  clinicalPatientName.value = row.name || row.patientName || '';
  clinicalError.value = '';
  Object.assign(clinicalForm, {
    id: null, patientId, dialysisType: '', dialysisStartDate: '', vascularAccess: '',
    primaryDiagnosis: '', allergyDrugs: '', targetDryWeight: null, fluidLimitMl: null, remark: ''
  });
  clinicalDialogVisible.value = true;
  clinicalLoading.value = true;
  try {
    const res = await getClinicalByPatient(patientId);
    if (!isCurrentClinical(epoch, patientId)) return;
    if (res.code !== 200 || (res.data && Number(res.data.patientId) !== Number(patientId))) throw new Error('Invalid clinical context');
    if (res.data) Object.assign(clinicalForm, res.data, { patientId });
    clinicalReady.value = true;
  } catch (e) {
    if (!isCurrentClinical(epoch, patientId)) return;
    clinicalError.value = '临床信息加载失败，请重试后再保存。';
    ElMessage.error(clinicalError.value);
  } finally {
    if (isCurrentClinical(epoch, patientId)) clinicalLoading.value = false;
  }
}

async function handleSaveClinical() {
  const epoch = clinicalEpoch, patientId = clinicalPatientId.value;
  if (clinicalSaving.value || !clinicalReady.value || !isCurrentClinical(epoch, patientId)
      || clinicalForm.patientId !== patientId) return;
  const snapshot = { ...clinicalForm };
  clinicalSaving.value = true;
  clinicalFormSaving.value = true;
  try {
    const res = await saveClinical(snapshot);
    if (!isCurrentClinical(epoch, patientId)) return;
    if (res.code === 200) {
      ElMessage.success('临床信息保存成功');
      clinicalDialogVisible.value = false;
    } else {
      ElMessage.error(res.msg || '保存失败，请重试。');
    }
  } catch (e) {
    if (isCurrentClinical(epoch, patientId)) ElMessage.error('保存失败，请重试。');
  } finally {
    clinicalSaving.value = false;
    if (epoch === clinicalEpoch) clinicalFormSaving.value = false;
  }
}

watch(clinicalDialogVisible, visible => { if (!visible) invalidateClinicalDialog(); }, { flush: 'sync' });
onUnmounted(invalidateClinicalDialog);

async function loadPatients() {
  try {
    const res = await getPatientList();
    if (res.code === 200) patients.value = res.data || [];
  } catch (e) {
    console.error(e);
  }
}

function showAddDialog() {
  if (profileUnmounted) return;
  invalidateProfileDialog();
  isEdit.value = false;
  Object.assign(form, {
    id: null, name: '', gender: '', birthDate: '', phone: '', idCard: '',
    address: '', emergencyContact: '', emergencyPhone: '', medicalHistory: '',
    remark: '', status: 1, specialtyRoleIds: []
  });
  selectedRolesReady.value = true;
  dialogVisible.value = true;
  if (!catalogReady.value) loadSpecialtyRoles();
}

async function showEditDialog(row) {
  if (!row?.id || profileUnmounted) return;
  invalidateProfileDialog();
  const epoch = profileEpoch, patientId = row.id;
  isEdit.value = true;
  const source = patients.value.find(item => item.id === patientId) ?? row;
  Object.assign(form, { ...source, specialtyRoleIds: [] });
  dialogVisible.value = true;
  await Promise.all([loadSpecialtyRoles(epoch), loadPatientSpecialties(epoch, patientId)]);
}

async function handleSave() {
  const epoch = profileEpoch;
  if (profileSaving.value || !isCurrentProfile(epoch) || !specialtyReady.value
      || specialtyLoading.value || !formRef.value) return;
  const save = isEdit.value ? updatePatient : savePatient;
  const snapshot = { ...form, specialtyRoleIds: [...form.specialtyRoleIds] };
  const validator = formRef.value;
  profileSaving.value = true;
  let submitted = false;
  try {
    const valid = await validator.validate();
    if (valid === false || !isCurrentProfile(epoch) || !specialtyReady.value || specialtyLoading.value) return;
    submitted = true;
    const res = await save(snapshot);
    if (!isCurrentProfile(epoch)) return;
    if (res.code === 200) {
      ElMessage.success(res.data || '保存成功');
      dialogVisible.value = false;
      loadPatients();
      window.dispatchEvent(new Event('patient-specialty-changed'));
    } else {
      ElMessage.error(res.msg || '保存失败');
    }
  } catch {
    if (submitted && isCurrentProfile(epoch)) ElMessage.error('保存失败，请重试。');
  } finally {
    if (isCurrentProfile(epoch)) profileSaving.value = false;
  }
}

async function handleDelete(id) {
  const res = await deletePatient(id);
  if (res.code === 200) {
    ElMessage.success('删除成功');
    loadPatients();
  } else {
    ElMessage.error(res.msg || '删除失败');
  }
}

onMounted(() => {
  loadPatients();
  loadSpecialtyRoles();
});
</script>

<style scoped src="@/styles/module-layout.css"></style>

<style scoped>
.nurse-assignment-entry{min-height:44px;min-width:44px}
.nurse-assignment-entry:focus-visible{outline:3px solid var(--care-600);outline-offset:3px}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.toolbar { justify-content: flex-end; margin-bottom: 20px; }
.toolbar :deep(.el-button) { min-height: 44px; white-space: normal; height: auto; line-height: 1.6; }
.clinical-patient-context { padding: 12px 16px; border-radius: 10px; background: var(--care-50); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
@media (max-width: 640px) { .toolbar { justify-content: flex-start; } }
</style>
