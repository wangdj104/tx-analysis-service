<template>
  <section class="reminder-panel">
    <header class="reminder-head">
      <div><h2>提醒列表</h2></div>
      <div class="head-actions"><el-button @click="requestBrowserNotification">启用浏览器通知</el-button><el-button type="primary" :disabled="!patientId" @click="openCreate"><el-icon><Plus /></el-icon>添加提醒</el-button></div>
    </header>
    <el-alert v-if="!patientId" title="请先选择患者，再管理用药提醒。" type="warning" :closable="false" show-icon />
    <div v-else-if="loadError" role="alert">
      <span>暂时无法读取用药提醒。</span>
      <el-button @click="load">重新加载</el-button>
    </div>
    <el-table v-else :data="rows" v-loading="loading" empty-text="暂无用药提醒" stripe>
      <el-table-column label="药品" min-width="150"><template #default="{ row }"><b>{{ row.medication?.drugName || medicationName(row.medicationId) }}</b><div class="muted">{{ row.dosage || '未填写剂量' }}</div></template></el-table-column>
      <el-table-column prop="remindTime" label="时间" width="100" />
      <el-table-column label="重复日期" min-width="190"><template #default="{ row }">{{ daysText(row.repeatDays) }}</template></el-table-column>
      <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
      <el-table-column label="已启用" width="90" align="center"><template #default="{ row }"><el-switch :model-value="row.enabled === 1" :disabled="pendingRows.has(row.id) || !!row.executionId" @change="toggle(row)" /></template></el-table-column>
      <el-table-column label="操作" min-width="140" fixed="right"><template #default="{ row }"><div class="table-actions"><router-link class="medication-typed-link" v-if="row.executionId" :to="`/medication?patientId=${row.patientId}&executionId=${row.executionId}`">{{medicationText('open')}}</router-link><el-button link type="primary" :disabled="pendingRows.has(row.id) || !!row.executionId" @click="openEdit(row)">编辑</el-button><el-popconfirm title="确认删除这条用药提醒吗？" @confirm="remove(row)"><template #reference><el-button link type="danger" :disabled="pendingRows.has(row.id) || !!row.executionId">删除</el-button></template></el-popconfirm></div></template></el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="form.id ? '编辑用药提醒' : '添加用药提醒'" width="min(560px, 94vw)" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" :disabled="saving" label-position="top">
        <el-form-item label="药品" prop="medicationId"><el-select v-model="form.medicationId" filterable style="width:100%"><el-option v-for="item in medications.filter(m => m.isActive === 1)" :key="item.id" :label="item.drugName" :value="item.id" /></el-select></el-form-item>
        <el-form-item label="提醒时间" prop="remindTime"><el-time-picker v-model="form.remindTime" format="HH:mm" value-format="HH:mm" style="width:100%" /></el-form-item>
        <el-form-item label="重复日期" prop="repeatDays"><el-checkbox-group v-model="form.repeatDays"><el-checkbox v-for="day in weekDays" :key="day.value" :value="day.value">{{ day.label }}</el-checkbox></el-checkbox-group></el-form-item>
        <el-form-item label="剂量"><el-input v-model="form.dosage" placeholder="例如：每次 1 片" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="3" maxlength="255" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="visible = false">取消</el-button><el-button type="primary" :loading="saving" @click="submit">保存</el-button></template>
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
const weekDays = [{ value: '1', label: '周一' }, { value: '2', label: '周二' }, { value: '3', label: '周三' }, { value: '4', label: '周四' }, { value: '5', label: '周五' }, { value: '6', label: '周六' }, { value: '7', label: '周日' }]
const form = reactive({ id: null, medicationId: null, remindTime: '08:00', repeatDays: ['1', '2', '3', '4', '5', '6', '7'], dosage: '', remark: '', enabled: 1 })
const rules = { medicationId: [{ required: true, message: '请选择药品', trigger: 'change' }], remindTime: [{ required: true, message: '请选择提醒时间', trigger: 'change' }], repeatDays: [{ type: 'array', required: true, min: 1, message: '请至少选择一天', trigger: 'change' }] }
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
    ElMessage.success('提醒已保存')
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
async function remove(row) { await runRowAction(row, deleteReminder, '提醒已删除') }
function medicationName(id) { return props.medications.find(x => x.id === id)?.drugName || '未知药品' }
function daysText(value) { const values = (value || '').split(','); if (values.length === 7) return '每天'; return weekDays.filter(x => values.includes(x.value)).map(x => x.label).join('、') || '未设置' }
async function requestBrowserNotification() { if (!('Notification' in window)) { ElMessage.warning('当前浏览器不支持通知'); return } const permission = await Notification.requestPermission(); ElMessage[permission === 'granted' ? 'success' : 'warning'](permission === 'granted' ? '浏览器通知已启用' : '未获得浏览器通知权限') }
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
