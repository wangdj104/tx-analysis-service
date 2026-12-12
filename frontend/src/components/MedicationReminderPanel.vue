<template>
  <section class="reminder-panel">
    <header class="reminder-head">
      <div><h2>Reminder list</h2></div>
      <div class="head-actions"><el-button @click="requestBrowserNotification">Enable browser notifications</el-button><el-button type="primary" :disabled="!patientId" @click="openCreate"><el-icon><Plus /></el-icon>Add reminder</el-button></div>
    </header>
    <el-alert v-if="!patientId" title="Select a patient before managing medication reminders." type="warning" :closable="false" show-icon />
    <div v-else-if="loadError" role="alert">
      <span>Unable to load medication reminders.</span>
      <el-button @click="load">Retry</el-button>
    </div>
    <el-table v-else :data="rows" v-loading="loading" empty-text="No medication reminders" stripe>
      <el-table-column label="Medication" min-width="150"><template #default="{ row }"><b>{{ row.medication?.drugName || medicationName(row.medicationId) }}</b><div class="muted">{{ row.dosage || 'Dose not provided' }}</div></template></el-table-column>
      <el-table-column prop="remindTime" label="Time" width="100" />
      <el-table-column label="Repeat days" min-width="190"><template #default="{ row }">{{ daysText(row.repeatDays) }}</template></el-table-column>
      <el-table-column prop="remark" label="Notes" min-width="160" show-overflow-tooltip />
      <el-table-column label="Enabled" width="90" align="center"><template #default="{ row }"><el-switch :model-value="row.enabled === 1" :disabled="pendingRows.has(row.id) || !!row.executionId" @change="toggle(row)" /></template></el-table-column>
      <el-table-column label="Actions" min-width="140" fixed="right"><template #default="{ row }"><div class="table-actions"><router-link class="medication-typed-link" v-if="row.executionId" :to="`/medication?patientId=${row.patientId}&executionId=${row.executionId}`">{{medicationText('open')}}</router-link><el-button link type="primary" :disabled="pendingRows.has(row.id) || !!row.executionId" @click="openEdit(row)">Edit</el-button><el-popconfirm title="Delete this medication reminder?" @confirm="remove(row)"><template #reference><el-button link type="danger" :disabled="pendingRows.has(row.id) || !!row.executionId">Delete</el-button></template></el-popconfirm></div></template></el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="form.id ? 'Edit medication reminder' : 'Add medication reminder'" width="min(560px, 94vw)" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" :disabled="saving" label-position="top">
        <el-form-item label="Medication" prop="medicationId"><el-select v-model="form.medicationId" filterable style="width:100%"><el-option v-for="item in medications.filter(m => m.isActive === 1)" :key="item.id" :label="item.drugName" :value="item.id" /></el-select></el-form-item>
        <el-form-item label="Reminder time" prop="remindTime"><el-time-picker v-model="form.remindTime" format="HH:mm" value-format="HH:mm" style="width:100%" /></el-form-item>
        <el-form-item label="Repeat days" prop="repeatDays"><el-checkbox-group v-model="form.repeatDays"><el-checkbox v-for="day in weekDays" :key="day.value" :value="day.value">{{ day.label }}</el-checkbox></el-checkbox-group></el-form-item>
        <el-form-item label="Dose"><el-input v-model="form.dosage" placeholder="For example: 1 tablet" /></el-form-item>
        <el-form-item label="Notes"><el-input v-model="form.remark" type="textarea" :rows="3" maxlength="255" /></el-form-item>
        <el-form-item label="Enabled"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="visible = false">Cancel</el-button><el-button type="primary" :loading="saving" @click="submit">Save</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup>
import { onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {medicationText} from '@/utils/medicationExecutionCopy'
import { deleteReminder, listReminders, saveReminder, toggleEnabled } from '@/api/medicationReminder'

const props = defineProps({ active: { type: Boolean, default: true }, patientId: { type: [Number, String], default: null }, medications: { type: Array, default: () => [] } })
const loadError = ref(false)
const rows = ref([]), loading = ref(false), saving = ref(false), visible = ref(false), formRef = ref(null)
const weekDays = [{ value: '1', label: 'Monday' }, { value: '2', label: 'Tuesday' }, { value: '3', label: 'Wednesday' }, { value: '4', label: 'Thursday' }, { value: '5', label: 'Friday' }, { value: '6', label: 'Saturday' }, { value: '7', label: 'Sunday' }]
const form = reactive({ id: null, medicationId: null, remindTime: '08:00', repeatDays: ['1', '2', '3', '4', '5', '6', '7'], dosage: '', remark: '', enabled: 1 })
const rules = { medicationId: [{ required: true, message: 'Select a medication', trigger: 'change' }], remindTime: [{ required: true, message: 'Select a reminder time', trigger: 'change' }], repeatDays: [{ type: 'array', required: true, min: 1, message: 'Select at least one day', trigger: 'change' }] }
const pendingRows = reactive(new Map())
let version = 0, patientVersion = 0, dialogVersion = 0, disposed = false

function invalidateDialog() { dialogVersion++; saving.value = false }
function currentPatient(id, generation) { return !disposed && id === props.patientId && generation === patientVersion }

async function load() {
  const id = props.patientId, v = ++version
  loadError.value = false
  if (!props.active || !id || disposed) { rows.value = []; loading.value = false; return }
  loading.value = true
  try {
    const res = await listReminders(id)
    if (v !== version || id !== props.patientId) return
    if (!Array.isArray(res.data)) throw new Error('INVALID_REMINDER_LIST')
    rows.value = res.data
  } catch {
    if (v !== version || id !== props.patientId) return
    rows.value = []
    loadError.value = true
  } finally {
    if (v === version) loading.value = false
  }
}
function reset() { Object.assign(form, { id: null, medicationId: null, remindTime: '08:00', repeatDays: ['1', '2', '3', '4', '5', '6', '7'], dosage: '', remark: '', enabled: 1 }) }
function openCreate() { if (!props.patientId || disposed) return; invalidateDialog(); reset(); visible.value = true }
function openEdit(row) { if (!props.patientId || disposed) return; invalidateDialog(); Object.assign(form, { id: row.id, medicationId: row.medicationId, remindTime: row.remindTime, repeatDays: (row.repeatDays || '').split(',').filter(Boolean), dosage: row.dosage || '', remark: row.remark || '', enabled: row.enabled ?? 1 }); visible.value = true }
async function submit() {
  if (saving.value || !visible.value || !props.patientId || !formRef.value || disposed) return
  const id = props.patientId, patient = patientVersion, dialog = dialogVersion
  const payload = { ...form, patientId: Number(id), repeatDays: form.repeatDays.join(',') }
  const current = () => currentPatient(id, patient) && dialog === dialogVersion && visible.value
  const unchanged = () => Object.keys(payload).every(key => key === 'patientId' ||
    payload[key] === (key === 'repeatDays' ? form.repeatDays.join(',') : form[key]))
  saving.value = true
  try {
    await formRef.value.validate()
    if (!current() || !unchanged()) return
    await saveReminder(payload)
    if (!current() || !unchanged()) return
    ElMessage.success('Reminder saved')
    visible.value = false
    await load()
  } finally {
    if (dialog === dialogVersion) saving.value = false
  }
}
async function runRowAction(row, action, message) {
  const id = row.id, patientId = props.patientId, patient = patientVersion
  if (!patientId || disposed || pendingRows.has(id)) return
  const token = Symbol()
  pendingRows.set(id, token)
  try {
    await action(id)
    if (!currentPatient(patientId, patient)) return
    if (message) ElMessage.success(message)
    await load()
  } finally {
    if (pendingRows.get(id) === token) pendingRows.delete(id)
  }
}
async function toggle(row) { await runRowAction(row, toggleEnabled) }
async function remove(row) { await runRowAction(row, deleteReminder, 'Reminder deleted') }
function medicationName(id) { return props.medications.find(x => x.id === id)?.drugName || 'Unknown medication' }
function daysText(value) { const values = (value || '').split(','); if (values.length === 7) return 'Every day'; return weekDays.filter(x => values.includes(x.value)).map(x => x.label).join(', ') || 'Not set' }
async function requestBrowserNotification() { if (!('Notification' in window)) { ElMessage.warning('This browser does not support notifications'); return } const permission = await Notification.requestPermission(); ElMessage[permission === 'granted' ? 'success' : 'warning'](permission === 'granted' ? 'Browser notifications enabled' : 'Browser notification permission was not granted') }
watch(visible, value => { if (!value) invalidateDialog() }, { flush: 'sync' })
watch(() => props.patientId, () => {
  patientVersion++
  invalidateDialog()
  visible.value = false
  rows.value = []
  version++
  loading.value = false
}, { flush: 'sync' })
// 隐藏时停止使用旧列表，保留未提交的弹窗，重新进入时读取最新提醒。
watch([() => props.patientId, () => props.active], load, { immediate: true })
onUnmounted(() => {
  disposed = true
  version++
  patientVersion++
  invalidateDialog()
  pendingRows.clear()
  loading.value = false
})
</script>

<style scoped>
.reminder-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 18px;
}
.reminder-head > div:first-child { flex: 1 1 260px; min-width: 0; }
.reminder-head h2 { margin: 0; }
.muted { margin: 0; color: var(--ink-500); font-size: 13px; }
.head-actions, .table-actions { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
.head-actions { min-width: 0; max-width: 100%; }
.head-actions :deep(.el-button), .table-actions :deep(.el-button + .el-button) { margin-left: 0; }
.head-actions :deep(.el-button) {
  max-width: 100%;
  min-height: 44px;
  height: auto;
  white-space: normal;
  line-height: 1.45;
}
.head-actions :deep(.el-button > span) { min-width: 0; overflow-wrap: anywhere; }
.reminder-panel :deep(.el-table__empty-text) { width: 90%; line-height: 1.6; padding-block: 12px; }
@media (max-width: 768px) {
  .reminder-head > div:first-child, .head-actions { flex-basis: 100%; }
  /* 按钮按文字所需宽度排列，空间不足时各占一行。 */
  .head-actions :deep(.el-button) { flex: 1 0 auto; }
}
.medication-typed-link{display:inline-flex;align-items:center;min-height:44px;max-width:100%;white-space:normal;overflow-wrap:anywhere;padding:4px 8px;box-sizing:border-box}
</style>
