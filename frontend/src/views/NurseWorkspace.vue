<template>
 <main class="nurse-workspace aw">
  <WorkspacePageHeader :title="t('title')" :description="t('nursingHelp')" eyebrow="NURSING COORDINATION" />
  <section class="nurse-patient-context" :aria-label="t('patient')">
  <label>{{t('patient')}}<select v-model="currentPatientId"><option :value="null">{{t('selectPatient')}}</option><option v-for="patient in patientList" :key="patient.id" :value="patient.id">{{patient.patientName||patient.name}} (#{{patient.id}})</option></select></label>
  <FollowUpList :patient-id="currentPatientId" />
  </section>
  <section v-if="careEnabled&&isNurse" class="nurse-plan-queue"><div class="nurse-queue-heading"><div><h2>{{t('plans')}}</h2><p>Review requests for help and tasks waiting for nursing review.</p></div><nav class="aw-controls" :aria-label="t('plans')"><button type="button" data-testid="nurse-help" :aria-pressed="queue==='HELP'" @click="selectQueue('HELP')">{{t('FOLLOW_UP')}}</button><button type="button" data-testid="nurse-review" :aria-pressed="queue==='REVIEW'" @click="selectQueue('REVIEW')">{{t('WAITING_REVIEW')}}</button></nav></div><PlanTaskList :patient-id="null" mode="NURSE" :queue="queue" /></section>
 </main>
</template>
<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import {ref,onMounted,onUnmounted} from 'vue'
import PlanTaskList from '@/components/care-plan/PlanTaskList.vue'
import FollowUpList from '@/components/alert-workflow/FollowUpList.vue'
import {useCurrentPatient} from '@/composables/useCurrentPatient'
import {getCarePlanCapabilities} from '@/api/carePlan'
import {captureAuthSession,isAuthSessionCurrent} from '@/utils/authSession'
import {t} from '@/utils/alertWorkflowCopy'
import '@/components/alert-workflow/workflow.css'
const {currentPatientId,patientList}=useCurrentPatient(),queue=ref('HELP'),careEnabled=ref(false),isNurse=ref(false),controller=new AbortController()
onMounted(async()=>{let roles=[];try{roles=JSON.parse(localStorage.getItem('userRoleCodes')||'[]')}catch{}isNurse.value=roles.includes('nurse');const auth=captureAuthSession(),actor=localStorage.getItem('userId');try{const result=await getCarePlanCapabilities({expectedAuth:{...auth,actorId:actor},signal:controller.signal});if(!controller.signal.aborted&&isAuthSessionCurrent(auth)&&actor===localStorage.getItem('userId'))careEnabled.value=result.data?.enabled===true}catch{}})
onUnmounted(()=>controller.abort())
function selectQueue(value){if(queue.value===value)return;const event=new Event('care-plan-before-context-change',{cancelable:true});window.dispatchEvent(event);if(!event.defaultPrevented)queue.value=value}
</script>
<style scoped>
.nurse-workspace { max-width: 1200px; min-width: 0; padding: 28px 32px 40px; margin: auto; }
.nurse-patient-context, .nurse-plan-queue { min-width: 0; padding: 22px; margin-bottom: 22px; border: 1px solid var(--line); border-radius: 16px; background: var(--paper); }
.nurse-patient-context > label { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; font-weight: 600; }
.nurse-patient-context select { box-sizing: border-box; min-height: 44px; width: min(360px,100%); padding: 8px 12px; border: 1px solid var(--line-strong); border-radius: 8px; background: var(--paper); color: var(--ink-950); font: inherit; }
.nurse-queue-heading { display: flex; align-items: flex-start; justify-content: space-between; flex-wrap: wrap; gap: 16px; padding-bottom: 16px; margin-bottom: 18px; border-bottom: 1px solid var(--line); }
.nurse-queue-heading h2 { margin: 0 0 6px; font-size: 20px; }
.nurse-queue-heading p { margin: 0; color: var(--ink-500); font-size: 14px; line-height: 1.7; }
.nurse-queue-heading .aw-controls { margin: 0; }
@media(max-width:600px) { .nurse-workspace { padding: 18px 14px 30px; } .nurse-patient-context, .nurse-plan-queue { padding: 16px; } .nurse-patient-context > label { align-items: stretch; flex-direction: column; } .nurse-patient-context select { width: 100%; } .nurse-queue-heading .aw-controls { width: 100%; } .nurse-queue-heading button { flex: 1; } }
</style>
