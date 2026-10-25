<template>
  <main class="automation-page">
    <el-alert v-if="!patientId" title="Select a family member in the top bar first." type="warning" :closable="false" show-icon/>
    <WorkspacePageHeader  :heading-level="2" title="Automated Health Analysis" description="Scheduled runs create review-required drafts. Notifications contain no clinical recommendation until you approve one." eyebrow="Personal care · Records">
          <p class="record-patient-context">Record ID <strong>{{ patientId ? patientId : 'Select a patient' }}</strong></p>
          <template #actions>
            <el-button type="primary" :disabled="!patientId" @click="openCreate">Add automation</el-button>
          </template>
        </WorkspacePageHeader>
    <section v-loading="loading" class="task-list">
      <el-empty v-if="!rows.length" description="No automated analysis task yet"/>
      <article v-for="row in rows" :key="row.id" class="task-card">
        <div class="task-main"><div><b>{{row.taskName}}</b><el-tag size="small" :type="row.enabled===1?'success':'info'">{{row.enabled===1?'Enabled':'Disabled'}}</el-tag></div><p>{{cycleText(row)}} · Last {{row.analysisRangeDays}} days · {{itemsText(row.analysisItems)}}</p><small>Next run: {{row.nextRunAt||'—'}} · Latest: {{statusText(row.lastRunStatus)}} {{row.lastRunAt||''}}</small><small v-if="row.lastError" class="error">{{row.lastError}}</small></div>
        <div class="task-actions"><el-button v-if="row.lastAnalysisContent" link @click="showResult(row)">View draft</el-button><el-button link :loading="runningId===row.id" :disabled="saving || (runningId != null && runningId !== row.id)" @click="runNow(row)">Run now</el-button><el-button link type="primary" :disabled="saving || runningId != null" @click="edit(row)">Edit</el-button><el-popconfirm title="Delete this automation?" @confirm="remove(row)"><template #reference><el-button link type="danger" :disabled="saving || runningId != null">Delete</el-button></template></el-popconfirm></div>
      </article>
    </section>
    <el-dialog v-model="visible" :title="form.id?'Edit automation':'Add automation'" width="min(680px,96vw)">
      <el-form :disabled="saving" :model="form" label-width="110px">
        <el-form-item label="Task name"><el-input v-model="form.taskName" maxlength="100"/></el-form-item>
        <el-form-item label="Frequency"><el-radio-group v-model="form.frequencyType"><el-radio-button value="DAILY">Daily</el-radio-button><el-radio-button value="WEEKLY">Weekly</el-radio-button><el-radio-button value="MONTHLY">Monthly</el-radio-button></el-radio-group></el-form-item>
        <el-form-item v-if="form.frequencyType==='DAILY'" label="Interval"><el-input-number v-model="form.intervalDays" :min="1" :max="30"/> days</el-form-item>
        <el-form-item v-if="form.frequencyType==='WEEKLY'" label="Weekday"><el-select v-model="form.dayOfWeek"><el-option v-for="(label,index) in weekdays" :key="index" :label="label" :value="index+1"/></el-select></el-form-item>
        <el-form-item v-if="form.frequencyType==='MONTHLY'" label="Day of month"><el-input-number v-model="form.dayOfMonth" :min="1" :max="28"/></el-form-item>
        <el-form-item label="Run Time"><el-time-picker v-model="form.runTime" value-format="HH:mm" format="HH:mm"/></el-form-item>
        <el-form-item label="Analysis range"><el-select v-model="form.analysisRangeDays"><el-option label="Last 7 days" :value="7"/><el-option label="Last 14 days" :value="14"/><el-option label="Last 30 days" :value="30"/><el-option label="Last 90 days" :value="90"/></el-select></el-form-item>
        <el-form-item label="Topics"><el-checkbox-group v-model="form.analysisItems"><el-checkbox v-for="item in itemOptions" :key="item.value" :value="item.value">{{item.label}}</el-checkbox></el-checkbox-group></el-form-item>
        <el-form-item label="Notification channel"><el-select v-model="form.channelIds" multiple clearable placeholder="Leave empty to use all enabled channels" style="width:100%"><el-option v-for="channel in channels" :key="channel.id" :label="channel.channelName||channel.channelType" :value="channel.id"/></el-select><small>The channel receives a draft-ready notice only. Reviewed text is sent only after explicit approval.</small></el-form-item>
        <el-form-item label="Enabled"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0"/></el-form-item>
      </el-form>
      <template #footer><el-button @click="visible=false">Cancel</el-button><el-button type="primary" :loading="saving" @click="submit">Save</el-button></template>
    </el-dialog>
    <el-dialog v-model="resultVisible" title="Latest analysis draft" width="min(760px,96vw)"><el-alert title="This draft has not been clinically approved. Review it in the Clinical Workbench before sharing." type="warning" :closable="false" show-icon/><pre class="analysis-result">{{resultContent}}</pre></el-dialog>
  </main>
</template>
<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import{onMounted,reactive,ref,watch}from'vue'
import{ElMessage,ElMessageBox}from'element-plus'
import{useCurrentPatient}from'@/composables/useCurrentPatient'
import{listNotificationChannels}from'@/api/notificationChannel'
import{deleteHealthAutomation,listHealthAutomations,runHealthAutomation,saveHealthAutomation}from'@/api/healthAutomation'
const{currentPatientId:patientId}=useCurrentPatient(),rows=ref([]),channels=ref([]),loading=ref(false),saving=ref(false),visible=ref(false),runningId=ref(null),resultVisible=ref(false),resultContent=ref('')
const weekdays=['Monday','Tuesday','Wednesday','Thursday','Friday','Saturday','Sunday']
const itemOptions=[{value:'DIALYSIS',label:'Dialysis and weight'},{value:'VITALS',label:'Blood pressure and glucose'},{value:'MEDICATION',label:'Medication adherence'},{value:'NUTRITION',label:'Nutrition and fluid intake'},{value:'COMPLICATION',label:'Complications and symptoms'}]
const form=reactive({id:null,taskName:'Weekly health review',frequencyType:'WEEKLY',intervalDays:1,dayOfWeek:1,dayOfMonth:1,runTime:'08:00',analysisRangeDays:30,analysisItems:itemOptions.map(x=>x.value),channelIds:[],enabled:1})
let loadVersion=0
async function load(){const version=++loadVersion,selected=patientId.value;if(!selected){rows.value=[];channels.value=[];loading.value=false;return}loading.value=true;try{const[a,b]=await Promise.all([listHealthAutomations(),listNotificationChannels()]);if(version!==loadVersion||selected!==patientId.value)return;rows.value=(a.data||[]).filter(x=>Number(x.patientId)===Number(selected));channels.value=(b.data||[]).filter(x=>x.enabled===1)}catch{}finally{if(version===loadVersion)loading.value=false}}
function reset(){Object.assign(form,{id:null,taskName:'Weekly health review',frequencyType:'WEEKLY',intervalDays:1,dayOfWeek:1,dayOfMonth:1,runTime:'08:00',analysisRangeDays:30,analysisItems:itemOptions.map(x=>x.value),channelIds:[],enabled:1})}
function openCreate(){if(saving.value||!patientId.value)return;reset();visible.value=true}
function edit(row){if(saving.value||runningId.value!=null||Number(row.patientId)!==Number(patientId.value))return;Object.assign(form,{...row,analysisItems:(row.analysisItems||'').split(',').filter(Boolean),channelIds:(row.notificationChannelIds||'').split(',').filter(Boolean).map(Number)});visible.value=true}
async function submit(){if(saving.value||!patientId.value)return;if(!form.taskName?.trim()){ElMessage.warning('Enter a task name.');return}if(!form.analysisItems.length){ElMessage.warning('Select at least one topic.');return}if(!form.runTime){ElMessage.warning('Choose a run time.');return}const selected=patientId.value;saving.value=true;try{await saveHealthAutomation({...form,patientId:selected,analysisItems:form.analysisItems.join(','),notificationChannelIds:form.channelIds.join(',')});ElMessage.success('Automation saved.');if(selected===patientId.value){visible.value=false;await load()}}catch{}finally{saving.value=false}}
async function runNow(row){
  if(runningId.value!=null||saving.value)return
  const selected=patientId.value,taskId=row.id
  if(row.patientId!=null&&Number(row.patientId)!==Number(selected))return
  runningId.value=taskId
  try{
    const uncertain=['UNKNOWN','NOTIFY_UNKNOWN'].includes(row.lastRunStatus),observedRunId=row.uncertainRunId,observedState=row.uncertainRunState
    if(uncertain&&(observedRunId==null||observedState!==row.lastRunStatus)){ElMessage.warning('The run state changed. Refresh and confirm again.');await load();return}
    if(uncertain)await ElMessageBox.confirm(observedState==='NOTIFY_UNKNOWN'?'The draft was saved, but notification delivery is uncertain. Confirmation keeps the existing draft and unblocks this task without generating or sending again. Continue?':'The previous AI request may have completed without a saved draft. Confirmation starts one new request and may repeat processing. Continue?','Confirm interrupted run',{type:'warning'})
    if(selected!==patientId.value)return
    await runHealthAutomation(taskId,uncertain,uncertain?observedRunId:null,uncertain?observedState:null)
    ElMessage.success(observedState==='NOTIFY_UNKNOWN'?'Existing draft kept; notifications were not sent again.':'Draft created and queued for review.')
    await load()
  }catch{await load()}finally{runningId.value=null}
}
async function remove(row){if(runningId.value!=null||saving.value)return;runningId.value=row.id;try{await deleteHealthAutomation(row.id);ElMessage.success('Deleted');await load()}catch{}finally{runningId.value=null}}
function showResult(row){resultContent.value=row.lastAnalysisContent||'No result';resultVisible.value=true}
function cycleText(row){if(row.frequencyType==='DAILY')return`Every ${row.intervalDays} day(s) at ${row.runTime}`;if(row.frequencyType==='WEEKLY')return`Every ${weekdays[(row.dayOfWeek||1)-1]} at ${row.runTime}`;return`Day ${row.dayOfMonth} of each month at ${row.runTime}`}
function itemsText(value){const set=(value||'').split(',');return itemOptions.filter(x=>set.includes(x.value)).map(x=>x.label).join(', ')}
function statusText(value){return({CLAIMED:'Run claimed',GENERATING:'Generating draft',NOTIFYING:'Sending draft notice',DRAFT_SAVED:'Draft saved; notice pending',UNKNOWN:'AI result uncertain; confirmation required',NOTIFY_UNKNOWN:'Draft saved; notification needs confirmation',DRAFT_READY_NOTIFY_UNCERTAIN:'Draft kept; notification uncertain',DRAFT_READY_NOTIFY_PARTIAL:'Draft ready; some notifications failed',DRAFT_READY:'Draft ready for review',DRAFT_READY_NOTIFY_FAILED:'Draft ready; notification failed',SUCCESS:'Completed',SUCCESS_NOTIFY_FAILED:'Completed; notification failed',FAILED:'Run failed'}[value]||'Not run yet')}
watch(patientId,()=>{loadVersion++;rows.value=[];resultContent.value='';resultVisible.value=false;visible.value=false;reset();load()});onMounted(load)
</script>
<style scoped>
.task-card{display:flex;align-items:center;justify-content:space-between;gap:18px}.automation-page h2{margin:0 0 6px}.automation-page p{margin:0;color:var(--ink-500)}.task-list{margin-top:18px}.task-card{padding:18px 20px;margin-bottom:12px;border:1px solid var(--line);border-radius:14px;background:var(--paper)}.task-main{display:grid;gap:7px;min-width:0}.task-main b{margin-right:10px}.task-main small{color:var(--ink-500)}.task-main .error{color:var(--danger)}.task-actions{display:flex;align-items:center;justify-content:flex-end;flex-wrap:wrap;gap:4px 10px}.task-actions .el-button+.el-button{margin-left:0}.el-checkbox-group{display:flex;flex-wrap:wrap;gap:4px 14px}.el-form-item small{display:block;color:var(--ink-500);margin-top:6px}.analysis-result{white-space:pre-wrap;line-height:1.75;font:inherit;color:var(--ink-950)}@media(max-width:700px){.task-card{align-items:flex-start;flex-direction:column}.task-actions{width:100%;justify-content:flex-start}}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.automation-page { min-width: 0; }
.task-list { display: grid; gap: 14px; }
.task-card { margin: 0; padding: 22px; align-items: flex-start; }
.task-main { flex: 1; }
.task-main p, .task-main small { line-height: 1.7; overflow-wrap: anywhere; }
.task-main b { font-size: 16px; line-height: 1.6; }
.task-main small { font-size: 13px; }
.task-actions { flex: 0 1 260px; gap: 8px; }
.task-actions :deep(.el-button) { min-height: 44px; }
@media (max-width: 700px) { .task-actions { flex-basis: auto; border-top: 1px solid var(--line); padding-top: 12px; } .task-card { padding: 18px; } }
</style>
