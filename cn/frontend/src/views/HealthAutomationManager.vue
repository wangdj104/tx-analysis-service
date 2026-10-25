<template>
  <main class="automation-page">
    <el-alert v-if="!patientId" title="请先在顶部选择家庭成员。" type="warning" :closable="false" show-icon/>
    <WorkspacePageHeader  :heading-level="2" title="自动健康分析" description="定时任务会生成待审核草稿；在人工批准前，通知中不会包含临床建议。" eyebrow="健康照护 · 记录与管理">
          <p class="record-patient-context">档案编号 <strong>{{ patientId ? patientId : '请先选择患者' }}</strong></p>
          <template #actions>
            <el-button type="primary" :disabled="!patientId" @click="openCreate">新增自动任务</el-button>
          </template>
        </WorkspacePageHeader>
    <section v-loading="loading" class="task-list">
      <el-empty v-if="!rows.length" description="暂无自动分析任务"/>
      <article v-for="row in rows" :key="row.id" class="task-card">
        <div class="task-main"><div><b>{{row.taskName}}</b><el-tag size="small" :type="row.enabled===1?'success':'info'">{{row.enabled===1?'启用':'停用'}}</el-tag></div><p>{{cycleText(row)}} · 分析近 {{row.analysisRangeDays}} 天 · {{itemsText(row.analysisItems)}}</p><small>下次运行：{{row.nextRunAt||'—'}} · 最近状态：{{statusText(row.lastRunStatus)}} {{row.lastRunAt||''}}</small><small v-if="row.lastError" class="error">{{row.lastError}}</small></div>
        <div class="task-actions"><el-button v-if="row.lastAnalysisContent" link @click="showResult(row)">查看草稿</el-button><el-button link :loading="runningId===row.id" :disabled="saving || (runningId != null && runningId !== row.id)" @click="runNow(row)">立即运行</el-button><el-button link type="primary" :disabled="saving || runningId != null" @click="edit(row)">编辑</el-button><el-popconfirm title="确认删除该自动任务吗？" @confirm="remove(row)"><template #reference><el-button link type="danger" :disabled="saving || runningId != null">删除</el-button></template></el-popconfirm></div>
      </article>
    </section>
    <el-dialog v-model="visible" :title="form.id?'编辑自动任务':'新增自动任务'" width="min(680px,96vw)">
      <el-form :disabled="saving" :model="form" label-width="110px">
        <el-form-item label="任务名称"><el-input v-model="form.taskName" maxlength="100"/></el-form-item>
        <el-form-item label="运行频率"><el-radio-group v-model="form.frequencyType"><el-radio-button value="DAILY">每天</el-radio-button><el-radio-button value="WEEKLY">每周</el-radio-button><el-radio-button value="MONTHLY">每月</el-radio-button></el-radio-group></el-form-item>
        <el-form-item v-if="form.frequencyType==='DAILY'" label="间隔"><el-input-number v-model="form.intervalDays" :min="1" :max="30"/> 天</el-form-item>
        <el-form-item v-if="form.frequencyType==='WEEKLY'" label="星期"><el-select v-model="form.dayOfWeek"><el-option v-for="(label,index) in weekdays" :key="index" :label="label" :value="index+1"/></el-select></el-form-item>
        <el-form-item v-if="form.frequencyType==='MONTHLY'" label="每月日期"><el-input-number v-model="form.dayOfMonth" :min="1" :max="28"/></el-form-item>
        <el-form-item label="运行时间"><el-time-picker v-model="form.runTime" value-format="HH:mm" format="HH:mm"/></el-form-item>
        <el-form-item label="分析范围"><el-select v-model="form.analysisRangeDays"><el-option label="近 7 天" :value="7"/><el-option label="近 14 天" :value="14"/><el-option label="近 30 天" :value="30"/><el-option label="近 90 天" :value="90"/></el-select></el-form-item>
        <el-form-item label="分析主题"><el-checkbox-group v-model="form.analysisItems"><el-checkbox v-for="item in itemOptions" :key="item.value" :value="item.value">{{item.label}}</el-checkbox></el-checkbox-group></el-form-item>
        <el-form-item label="通知渠道"><el-select v-model="form.channelIds" multiple clearable placeholder="留空则使用全部已启用渠道" style="width:100%"><el-option v-for="channel in channels" :key="channel.id" :label="channel.channelName||channel.channelType" :value="channel.id"/></el-select><small>渠道只会收到草稿已生成通知；审核后的内容仅在人工明确批准后发送。</small></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0"/></el-form-item>
      </el-form>
      <template #footer><el-button @click="visible=false">取消</el-button><el-button type="primary" :loading="saving" @click="submit">保存</el-button></template>
    </el-dialog>
    <el-dialog v-model="resultVisible" title="最新分析草稿" width="min(760px,96vw)"><el-alert title="此草稿使用运行开始时的设置，尚未通过临床审核，分享前请在临床工作台完成审核。" type="warning" :closable="false" show-icon/><pre class="analysis-result">{{resultContent}}</pre></el-dialog>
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
const weekdays=['周一','周二','周三','周四','周五','周六','周日']
const itemOptions=[{value:'DIALYSIS',label:'透析与体重'},{value:'VITALS',label:'血压与血糖'},{value:'MEDICATION',label:'用药依从性'},{value:'NUTRITION',label:'营养与液体摄入'},{value:'COMPLICATION',label:'并发症与症状'}]
const form=reactive({id:null,taskName:'每周健康回顾',frequencyType:'WEEKLY',intervalDays:1,dayOfWeek:1,dayOfMonth:1,runTime:'08:00',analysisRangeDays:30,analysisItems:itemOptions.map(x=>x.value),channelIds:[],enabled:1})
let loadVersion=0
async function load(){const version=++loadVersion,selected=patientId.value;if(!selected){rows.value=[];channels.value=[];loading.value=false;return}loading.value=true;try{const[a,b]=await Promise.all([listHealthAutomations(),listNotificationChannels()]);if(version!==loadVersion||selected!==patientId.value)return;rows.value=(a.data||[]).filter(x=>Number(x.patientId)===Number(selected));channels.value=(b.data||[]).filter(x=>x.enabled===1)}catch{}finally{if(version===loadVersion)loading.value=false}}
function reset(){Object.assign(form,{id:null,taskName:'每周健康回顾',frequencyType:'WEEKLY',intervalDays:1,dayOfWeek:1,dayOfMonth:1,runTime:'08:00',analysisRangeDays:30,analysisItems:itemOptions.map(x=>x.value),channelIds:[],enabled:1})}
function openCreate(){if(saving.value||!patientId.value)return;reset();visible.value=true}
function edit(row){if(saving.value||runningId.value!=null||Number(row.patientId)!==Number(patientId.value))return;Object.assign(form,{...row,analysisItems:(row.analysisItems||'').split(',').filter(Boolean),channelIds:(row.notificationChannelIds||'').split(',').filter(Boolean).map(Number)});visible.value=true}
async function submit(){if(saving.value||!patientId.value)return;if(!form.taskName?.trim()){ElMessage.warning('请输入任务名称。');return}if(!form.analysisItems.length){ElMessage.warning('请至少选择一个分析主题。');return}if(!form.runTime){ElMessage.warning('请选择运行时间。');return}const selected=patientId.value;saving.value=true;try{await saveHealthAutomation({...form,patientId:selected,analysisItems:form.analysisItems.join(','),notificationChannelIds:form.channelIds.join(',')});ElMessage.success('自动任务已保存。');if(selected===patientId.value){visible.value=false;await load()}}catch{}finally{saving.value=false}}
async function runNow(row){
  if(runningId.value!=null||saving.value)return
  const selected=patientId.value,taskId=row.id
  if(row.patientId!=null&&Number(row.patientId)!==Number(selected))return
  runningId.value=taskId
  try{
    const uncertain=['UNKNOWN','NOTIFY_UNKNOWN'].includes(row.lastRunStatus),observedRunId=row.uncertainRunId,observedState=row.uncertainRunState
    if(uncertain&&(observedRunId==null||observedState!==row.lastRunStatus)){ElMessage.warning('运行状态已改变，请刷新后重新确认。');await load();return}
    if(uncertain)await ElMessageBox.confirm(observedState==='NOTIFY_UNKNOWN'?'草稿已保存，但通知结果不确定。确认后保留原稿并解除阻塞，不会再次生成或发送通知。继续吗？':'上次 AI 请求可能已完成，但未保存草稿。确认后将发起一次新请求，可能重复处理。继续吗？','确认中断运行',{type:'warning'})
    if(selected!==patientId.value)return
    await runHealthAutomation(taskId,uncertain,uncertain?observedRunId:null,uncertain?observedState:null)
    ElMessage.success(observedState==='NOTIFY_UNKNOWN'?'已保留原草稿；未重新发送通知。':'草稿已生成并进入待审核队列。')
    await load()
  }catch{await load()}finally{runningId.value=null}
}
async function remove(row){if(runningId.value!=null||saving.value)return;runningId.value=row.id;try{await deleteHealthAutomation(row.id);ElMessage.success('已删除');await load()}catch{}finally{runningId.value=null}}
function showResult(row){resultContent.value=row.lastAnalysisContent||'暂无结果';resultVisible.value=true}
function cycleText(row){if(row.frequencyType==='DAILY')return`每 ${row.intervalDays} 天 ${row.runTime}`;if(row.frequencyType==='WEEKLY')return`每${weekdays[(row.dayOfWeek||1)-1]} ${row.runTime}`;return`每月 ${row.dayOfMonth} 日 ${row.runTime}`}
function itemsText(value){const set=(value||'').split(',');return itemOptions.filter(x=>set.includes(x.value)).map(x=>x.label).join(', ')}
function statusText(value){return({CLAIMED:'运行已认领',GENERATING:'正在生成草稿',NOTIFYING:'正在发送草稿通知',DRAFT_READY_NOTIFY_PARTIAL:'草稿待审核，部分通知失败',PREVIOUS_SETTINGS_RUNNING:'正在完成旧设置的运行',PREVIOUS_SETTINGS_COMPLETE:'旧设置的运行已结束',RUNNING:'运行中',RECOVERING:'正在恢复',DRAFT_SAVED:'草稿已保存，通知待发送',UNKNOWN:'AI 结果不确定，需确认',NOTIFY_UNKNOWN:'草稿已保存，通知结果需确认',DRAFT_READY_NOTIFY_UNCERTAIN:'草稿已保留，通知结果不确定',DRAFT_READY:'草稿待审核',DRAFT_READY_NOTIFY_FAILED:'草稿待审核，通知发送失败',SUCCESS:'已完成',SUCCESS_NOTIFY_FAILED:'已完成，通知发送失败',FAILED:'运行失败'}[value]||'尚未运行')}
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
