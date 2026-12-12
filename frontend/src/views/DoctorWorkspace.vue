<template>
  <main ref="workflowFallback" class="doctor-page" tabindex="-1">
    <WorkspacePageHeader title="Doctor Workspace" eyebrow="Clinical workspace">
      <template #actions>
        <div class="doctor-actions">
          <router-link to="/care-journey?tab=consultation" class="consultation-link">
            <el-icon aria-hidden="true"><ChatDotRound /></el-icon>Consultation inbox
          </router-link>
          <router-link to="/care-journey?tab=operations" class="consultation-link">
            <el-icon aria-hidden="true"><Calendar /></el-icon>Appointments & availability
          </router-link>
          <el-button :loading="loading" :disabled="navigationLocked" @click="loadAll">
            <el-icon aria-hidden="true"><Refresh /></el-icon>Refresh
          </el-button>
        </div>
      </template>
    </WorkspacePageHeader>

    <p v-if="summaryState === 'loading'" role="status">Loading workspace…</p>
    <p v-else-if="summaryState === 'error'" role="alert">Workspace information is unavailable. Refresh to try again.</p>
    <p v-else-if="summaryState === 'idle'" role="status">Refresh to load workspace information.</p>
    <section class="workload" aria-labelledby="doctor-workload">
      <h2 id="doctor-workload">Workload across all assigned patients</h2>
      <div class="workload-grid">
        <button type="button" class="workload-tile" :aria-pressed="tab === 'reviews'" :disabled="!canNavigate" @click="showWork('reviews')">
          <span><el-icon aria-hidden="true"><Tickets /></el-icon>Pending reviews</span>
          <strong>{{ metricValue('pendingReviews') }}</strong>
          <small>Records & AI analyses</small>
        </button>
        <button type="button" class="workload-tile" :class="{ urgent: summary.criticalPatients > 0 }" :aria-pressed="tab === 'patients' && criticalOnly" :disabled="!canNavigate" @click="showWork('patients', true)">
          <span><el-icon aria-hidden="true"><Warning /></el-icon>Critical patients</span>
          <strong>{{ metricValue('criticalPatients') }}</strong>
          <small>Open critical alerts</small>
        </button>
        <button type="button" class="workload-tile" :aria-pressed="tab === 'patients' && !criticalOnly" :disabled="!canNavigate" @click="showWork('patients')">
          <span><el-icon aria-hidden="true"><User /></el-icon>Assigned patients</span>
          <strong>{{ metricValue('assignedPatients') }}</strong>
          <small>Find by name or ID</small>
        </button>
        <article class="workload-tile">
          <span><el-icon aria-hidden="true"><Notebook /></el-icon>Active plans</span>
          <strong>{{ metricValue('activePlans') }}</strong>
          <small>All internal care plans</small>
        </article>
      </div>
    </section>

    <div class="doctor-columns">
      <aside class="panel patient-tools" aria-labelledby="patient-tools-title">
        <h2 id="patient-tools-title">Current patient</h2>
        <el-select v-model="selectedPatientId" filterable :disabled="!canNavigate || !patients.length" aria-label="Select by name or record ID" placeholder="Name or record ID" @change="loadPatientContext">
          <el-option v-for="p in patientChoices" :key="p.id" :label="patientLabel(p)" :value="p.id" />
        </el-select>
        <p v-if="currentRow" class="patient-readout">
          <span>{{ currentRow.careTeamRole }}</span>
          <strong v-if="Number(currentRow.criticalAlerts) > 0">Critical alerts · {{ currentRow.criticalAlerts }}</strong>
        </p>
        <nav class="patient-shortcuts" aria-label="Current patient tools">
          <button v-for="tool in patientTools" :key="tool.key" type="button" :aria-pressed="tab === tool.key" :disabled="!canNavigate || !currentRow" @click="showWork(tool.key)">
            <el-icon aria-hidden="true"><component :is="tool.icon" /></el-icon>{{ tool.label }}
            <el-icon aria-hidden="true"><ArrowRight /></el-icon>
          </button>
        </nav>
        <p v-if="collaborationEditing" role="status">Close the plan editor or detail to change context.</p>
        <p v-if="contextState === 'loading'" role="status">Loading patient notes and plans…</p>
        <p v-else-if="contextState === 'error'" role="alert">Patient notes and plans are unavailable. Select the patient again or refresh to retry.</p>
      </aside>

      <div ref="workArea" class="work-area" tabindex="-1" role="region" aria-labelledby="work-heading">
        <div class="work-heading">
          <h2 id="work-heading">{{ workTitle }}</h2>
          <span>{{ patientTool ? patientLabel(currentRow) : 'All assigned patients' }}</span>
        </div>
        <section v-show="tab === 'reviews'" class="panel review-list">
          <p v-if="summaryState === 'ready'" class="review-subset" role="status">
            Showing {{ reviews.length }} of {{ metricValue('pendingReviews') }} pending reviews · Up to six per refresh
          </p>
          <article v-for="(item,index) in reviews" :key="item.sourceType+'-'+item.sourceId+'-'+index" class="review-card">
            <div class="review-body"><span class="eyebrow">{{ sourceLabel(item.sourceType) }}</span><h3>{{ item.patientName }} · Record #{{ item.patientId }} · {{ item.title }}</h3><p>{{ item.occurredAt || 'Date unavailable' }}<template v-if="item.confidence != null"> · Confidence {{ Math.round(Number(item.confidence)*100) }}%</template></p>
              <section v-if="item.sourceType === 'MEDICAL_RECORD'" class="queue-qualification">
                <strong>{{ reviewCategory(item) }}</strong>
                <p>{{ reviewPresentation(item).sourceText }}</p>
                <p v-if="reviewPresentation(item).sourceActorText">{{ reviewPresentation(item).sourceActorText }}</p>
                <p v-if="reviewPresentation(item).doctorText">{{ reviewPresentation(item).doctorText }}</p>
                <p v-if="reviewPresentation(item).doctorActorText">{{ reviewPresentation(item).doctorActorText }}</p>
                <p class="queue-automatic" :data-tone="reviewPresentation(item).automaticTone">{{ reviewPresentation(item).automaticText }}</p>
                <p v-if="reviewPresentation(item).observationText">{{ reviewPresentation(item).observationText }}</p>
                <p v-if="item.verificationStatus != null">{{ reviewPresentation(item).legacyHeading }}: {{ verificationLabel(item.verificationStatus) }}</p>
                <p>Source verification and a recorded DOCTOR review are not a diagnosis or a judgment of clinical fitness</p>
                <p v-if="item.reviewChannel === 'DOCTOR' && reviewPresentation(item).mode === 'PARTICIPANT' && !reviewPresentation(item).mismatch">Separate review is read-only here</p>
                <p v-if="item.reviewChannel === 'LEGACY' && reviewPresentation(item).mode === 'UNAVAILABLE'" role="status">Review information is unavailable. You can view the source; legacy submission remains disabled unless a fresh preview establishes eligibility.</p>
              </section>
            </div>
            <div class="review-actions"><el-button type="primary" plain @click="openReview(item)">{{ reviewAction(item) }}</el-button><el-button v-if="item.sourceType === 'MEDICAL_RECORD'" data-testid="doctor-review-workflow-launch" plain @click="openReviewWorkflow(item)">{{ workflowCopy.doctorEntry }}</el-button></div>
          </article>
          <el-empty v-if="summaryState === 'ready' && !reviews.length" description="No review tasks returned for this view" />
        </section>

        <section v-show="tab === 'patients'" class="panel assigned-panel">
          <div class="directory-filters">
            <el-input v-model="query" clearable maxlength="100" :prefix-icon="Search" placeholder="Search name or record ID" aria-label="Search assigned patients by name or ID" />
            <button type="button" :aria-pressed="criticalOnly" @click="criticalOnly = !criticalOnly">
              <el-icon aria-hidden="true"><Warning /></el-icon>Critical only
            </button>
            <span role="status">{{ filteredPatients.length }} of {{ patients.length }} shown</span>
          </div>
          <ul class="directory">
            <li v-for="(row, index) in filteredPatients" :key="row.id + '-' + index">
              <div>
                <button type="button" class="patient-link" @click="selectPatient(row)">{{ patientLabel(row) }}</button>
                <p>{{ row.careTeamRole }} <strong v-if="Number(row.criticalAlerts)>0" class="critical-count">Critical alerts · {{ row.criticalAlerts }}</strong></p>
              </div>
              <div class="vital-time"><span>Latest vital sign</span>{{ row.lastVitalAt ? recordedTime(row.lastVitalAt) : 'No reading' }}</div>
              <div class="directory-actions">
                <el-button link type="primary" @click="openNote(row)">Add note</el-button>
                <el-button link @click="openPlan(row)">Care plan</el-button>
              </div>
            </li>
          </ul>
          <div v-if="summaryState === 'ready' && !filteredPatients.length" class="no-matches">
            <p>{{ patients.length ? 'No patients match these filters' : 'No patients have been assigned' }}</p>
            <el-button v-if="patients.length" link type="primary" @click="showWork('patients')">Clear filters</el-button>
          </div>
        </section>

        <section v-show="tab === 'followup'" class="panel"><FollowUpList :patient-id="selectedPatientId" /></section>
        <section v-show="tab === 'medication'" class="panel"><ReconciliationPanel :patient-id="selectedPatientId" :navigation-key="tab" /></section>
        <section v-show="tab === 'notes'" class="panel">
          <div class="timeline">
          <article v-for="note in notes" :key="note.id"><span>{{ note.noteType }} · {{ note.createdAt }}</span><h3>{{ note.doctorName || 'Care-team clinician' }}</h3><p>{{ note.noteText }}</p><el-tag size="small">{{ note.visibility === 'PATIENT' ? 'Visible to patient' : 'Care team only' }}</el-tag></article>
          <el-empty v-if="contextState === 'ready' && selectedPatientId && !notes.length" description="No clinical notes for this patient" />
        </div>
        </section>
        <section v-show="tab === 'plans'" class="panel">
          <router-link v-if="selectedPatientId" :to="`/care-plans/reports?patientId=${selectedPatientId}`" class="consultation-link" data-testid="doctor-execution-report">Visit preparation · all plans</router-link><CollaborationPlans :patient-id="selectedPatientId" :legacy-plans="plans" @editing="collaborationEditing=$event" /><h2>Historical internal plans</h2><p>These existing clinician records remain internal. Copying to a collaboration draft does not publish them.</p><div class="plan-grid">
          <article v-for="plan in plans" :key="plan.id"><el-tag>Historical internal plan · {{ plan.status }}</el-tag><h3>{{ plan.title }}</h3><p>{{ plan.instructions }}</p><small>{{ plan.planType }} · Target {{ plan.targetDate || 'ongoing' }}</small></article>
          <el-empty v-if="contextState === 'ready' && selectedPatientId && !plans.length" description="No care plans for this patient" />
        </div>
        </section>
      </div>
    </div>

    <el-dialog v-model="noteVisible" title="Add clinical note" width="min(560px,94vw)">
      <el-form label-position="top"><el-form-item label="Patient"><b>{{ activePatient?.name }} · Record #{{ activePatient?.id }}</b></el-form-item><el-form-item label="Note type"><el-select v-model="noteForm.noteType"><el-option label="Follow-up" value="FOLLOW_UP"/><el-option label="Assessment" value="ASSESSMENT"/><el-option label="Medication" value="MEDICATION"/></el-select></el-form-item><el-form-item label="Visibility"><el-radio-group v-model="noteForm.visibility"><el-radio value="CARE_TEAM">Care team only</el-radio><el-radio value="PATIENT">Visible to patient</el-radio></el-radio-group></el-form-item><el-form-item label="Clinical note"><el-input v-model="noteForm.noteText" type="textarea" :rows="5" maxlength="4000" show-word-limit/></el-form-item></el-form>
      <template #footer><el-button @click="noteVisible=false">Cancel</el-button><el-button type="primary" :loading="saving" @click="submitNote">Save note</el-button></template>
    </el-dialog>
    <el-dialog v-model="planVisible" title="Create historical internal plan" width="min(600px,94vw)">
      <el-form label-position="top"><el-form-item label="Patient"><b>{{ activePatient?.name }} · Record #{{ activePatient?.id }}</b></el-form-item><el-form-item label="Plan title"><el-input v-model="planForm.title" maxlength="160"/></el-form-item><el-form-item label="Plan type"><el-select v-model="planForm.planType"><el-option label="Follow-up" value="FOLLOW_UP"/><el-option label="Medication" value="MEDICATION"/><el-option label="Dialysis" value="DIALYSIS"/><el-option label="Nutrition" value="NUTRITION"/></el-select></el-form-item><el-form-item label="Target date"><el-date-picker v-model="planForm.targetDate" value-format="YYYY-MM-DD"/></el-form-item><el-form-item label="Instructions"><el-input v-model="planForm.instructions" type="textarea" :rows="5" maxlength="4000" show-word-limit/></el-form-item></el-form>
      <template #footer><el-button @click="planVisible=false">Cancel</el-button><el-button type="primary" :loading="saving" @click="submitPlan">Save internal plan</el-button></template>
    </el-dialog>
    <MedicalReviewWorkflowDialog v-if="workflowTarget" :key="workflowTarget.epoch" :record-id="workflowTarget.recordId" :patient-id="workflowTarget.patientId" :patient-name="workflowTarget.patientName" initial-channel="DOCTOR" :current-patient-id="workflowGlobalPatient" :context-patient-id="selectedPatientId" :route-key="route.fullPath" :navigation-key="tab" :fallback-element="workflowFallback" @closed="workflowTarget.closed" @changed="workflowTarget.changed" @view-state="workflowTarget.viewState" />
    <AiAnalysisReviewDialog v-if="aiReviewTarget" :key="reviewTargetEpoch" :item="aiReviewTarget" @closed="aiReviewTarget=null" @reviewed="reviewCompleted" />
    <MedicalRecordReviewDialog v-if="medicalReviewTarget" :key="reviewTargetEpoch" :record-id="medicalReviewTarget.recordId" :patient-id="medicalReviewTarget.patientId" workspace @closed="medicalReviewTarget=null" @reviewed="reviewCompleted" />
  </main>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import {recordedTime} from '@/utils/originalMeasurementPresentation';
import ReconciliationPanel from '@/components/medication-execution/ReconciliationPanel.vue';
import FollowUpList from '@/components/alert-workflow/FollowUpList.vue';
import AiAnalysisReviewDialog from '@/components/care-plan/AiAnalysisReviewDialog.vue';
import MedicalReviewWorkflowDialog from '@/components/medical-record/MedicalReviewWorkflowDialog.vue';
import { medicalReviewWorkflowCopy as workflowCopy } from '@/components/medical-record/medicalReviewWorkflowCopy';
import { useCurrentPatient } from '@/composables/useCurrentPatient';
import MedicalRecordReviewDialog from '@/components/MedicalRecordReviewDialog.vue';
import { computed, defineComponent, h, inject, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue';
import { ArrowRight, Bell, Calendar, ChatDotRound, Document, FirstAidKit, Notebook, Refresh, Search, Tickets, User, Warning } from '@element-plus/icons-vue';
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute } from 'vue-router';
import PlanEditor from '@/components/care-plan/PlanEditor.vue';
import PlanDetail from '@/components/care-plan/PlanDetail.vue';
import PlanReviewQueue from '@/components/care-plan/PlanReviewQueue.vue';
import { getCarePlanCapabilities } from '@/api/carePlan';
import { captureAuthSession, isAuthSessionCurrent, readPermissionCache, AUTH_STORAGE_KEYS } from '@/utils/authSession';
import { medicalReviewPresentation } from '@/utils/medicalReviewQualification';
import { ElMessage, ElMessageBox } from 'element-plus';
import { getDoctorSummary, getDoctorNotes, getDoctorPlans, saveDoctorNote, saveDoctorPlan, completeDoctorReview } from '@/api/doctorWorkspace';

const CollaborationPlans = defineComponent({
  props: { patientId: { type: Number, default: null }, legacyPlans: { type: Array, default: () => [] } },
  emits: ['editing'],
  setup(props,{emit}) {
    const enabled=ref(false), editorVisible=ref(false), editorRef=ref(null), legacySource=ref(null), detailId=ref(null), detailRef=ref(null), refreshKey=ref(0), message=ref('');
    let epoch=0,controller=null;
    async function checkCapability(){const e=++epoch;controller?.abort();controller=new AbortController();enabled.value=false;editorVisible.value=false;detailId.value=null;legacySource.value=null;const auth=captureAuthSession(),actor=localStorage.getItem('userId');try{const result=await getCarePlanCapabilities({expectedAuth:{...auth,actorId:actor},signal:controller.signal});if(e===epoch&&isAuthSessionCurrent(auth)&&actor===localStorage.getItem('userId'))enabled.value=!!result.data?.enabled}catch{if(e===epoch)message.value='Collaboration plans could not be loaded in this session.'}}
    function requestLeave(){if(editorVisible.value && (!editorRef.value || !editorRef.value.requestLeave()))return false;return detailRef.value?.requestLeave?.()??true}
    function contextChange(event){if(!event.defaultPrevented && !requestLeave())event.preventDefault()}
    onBeforeRouteLeave(requestLeave);onBeforeRouteUpdate(requestLeave);
    onMounted(()=>window.addEventListener('care-plan-before-context-change',contextChange));
    function canChange(){return !editorVisible.value && (!detailRef.value || detailRef.value.requestLeave())}
    function openEditor(source=null){if(!enabled.value||!props.patientId||!canChange())return;detailId.value=null;legacySource.value=source;editorVisible.value=true}
    function openDetail(id){if(!canChange())return;detailId.value=id}
    function closeDetail(){if(canChange())detailId.value=null}
    function saved(){refreshKey.value++}
    function closed(){editorVisible.value=false;legacySource.value=null;refreshKey.value++}
    watch(()=>[editorVisible.value,detailId.value],()=>emit('editing',editorVisible.value||!!detailId.value),{flush:'sync'});
    watch(()=>props.patientId,checkCapability,{immediate:true,flush:'sync'});
    onUnmounted(()=>{epoch++;controller?.abort();window.removeEventListener('care-plan-before-context-change',contextChange)});
    return ()=>h('section',{class:'collaboration-plans'},enabled.value?[
      h('h2','Collaboration plans'),h('p','Private drafts, published actions and review queues use a separate, explicitly published workflow.'),
      props.patientId?h('button',{type:'button',disabled:editorVisible.value,'data-testid':'new-collaboration-draft',onClick:()=>openEditor()},'Create private collaboration draft'):h('p','Select an assigned patient to create a draft.'),
      ...props.legacyPlans.map(plan=>h('button',{key:plan.id,type:'button',disabled:editorVisible.value||!props.patientId,'data-testid':`copy-legacy-${plan.id}`,onClick:()=>openEditor(plan)},`Copy “${plan.title}” to a private collaboration draft`)),
      editorVisible.value?h(PlanEditor,{ref:editorRef,patientId:props.patientId,legacySource:legacySource.value,onSaved:saved,onClosed:closed}):null,
      !editorVisible.value?h(PlanReviewQueue,{key:refreshKey.value,patientId:props.patientId,onOpen:openDetail}):null,
      detailId.value?h('div',[h('button',{type:'button',onClick:closeDetail},'Close plan detail'),h(PlanDetail,{ref:detailRef,planId:detailId.value,onChanged:saved})]):null
    ]:message.value?h('p',{role:'status'},message.value):[])
  }
});

const loading=ref(false),saving=ref(false),tab=ref('reviews'),summary=ref({}),patients=ref([]),reviews=ref([]),notes=ref([]),plans=ref([]),selectedPatientId=ref(null),activePatient=ref(null),noteVisible=ref(false),planVisible=ref(false),collaborationEditing=ref(false);
const noteForm=reactive({noteType:'FOLLOW_UP',visibility:'CARE_TEAM',noteText:''});
const planForm=reactive({title:'',planType:'FOLLOW_UP',targetDate:'',instructions:''});
const medicalReviewTarget=ref(null),aiReviewTarget=ref(null),reviewTargetEpoch=ref(0),reviewCompleted=ref(null);
const summaryState = ref('idle'), contextState = ref('idle');
const { currentPatientId: workflowGlobalPatient } = useCurrentPatient();
const workflowTarget = ref(null), workflowFallback = ref(null), workflowViewState = reactive({ locked: false, dirty: false });
const workArea = ref(null), query = ref(''), criticalOnly = ref(false);
const patientTools = [
  { key: 'followup', label: 'Alert follow-up', icon: Bell },
  { key: 'medication', label: 'Medication reconciliation', icon: FirstAidKit },
  { key: 'notes', label: 'Clinical notes', icon: Document },
  { key: 'plans', label: 'Care plans', icon: Notebook }
];
const patientTool = computed(() => patientTools.find(tool => tool.key === tab.value));
const workTitle = computed(() => patientTool.value?.label || (tab.value === 'reviews'
  ? 'Review queue' : criticalOnly.value ? 'Critical patients' : 'Patient directory'));
const patientLabel = row => row ? [row.name, '#' + row.id].filter(Boolean).join(' · ') : '—';
const currentRow = computed(() => patients.value.find(row => String(row.id) === String(selectedPatientId.value)));
// 患者可有多个有效分配，切换器按档案去重，名册保留服务端的分配顺序与范围。
const patientChoices = computed(() => [...new Map(patients.value.map(row => [String(row.id), row])).values()]);
const filteredPatients = computed(() => {
  const term = query.value.trim().toLowerCase();
  return patients.value.filter(row => (!criticalOnly.value || Number(row.criticalAlerts) > 0)
    && patientLabel(row).toLowerCase().includes(term));
});
const navigationLocked = computed(() => !!(saving.value || collaborationEditing.value || workflowTarget.value
  || medicalReviewTarget.value || aiReviewTarget.value || noteVisible.value || planVisible.value));
const canNavigate = computed(() => summaryState.value === 'ready' && !navigationLocked.value);

function showWork(target, critical = false) {
  if (!canNavigate.value || !owns(summaryOwner)) return;
  if (target === 'patients') {
    query.value = '';
    criticalOnly.value = critical;
  } else if (target !== 'reviews' && !currentRow.value) return;
  tab.value = target;
  nextTick(() => {
    if (disposed || tab.value !== target || !owns(summaryOwner)) return;
    workArea.value?.focus({ preventScroll: true });
    const area = workArea.value?.getBoundingClientRect();
    if (area && (area.top > window.innerHeight * 0.65 || area.top < 0)) {
      workArea.value.scrollIntoView({ block: 'start' });
    }
  });
}

let workflowEpoch = 0;
function retireReviewWorkflow() { workflowEpoch++; workflowTarget.value = null; Object.assign(workflowViewState, { locked: false, dirty: false }); }
function openReviewWorkflow(item) {
  if (!owns(summaryOwner) || summaryState.value !== 'ready' || !reviews.value.includes(item) || item?.sourceType !== 'MEDICAL_RECORD' || !safeId(item.sourceId) || !safeId(item.patientId)
      || workflowTarget.value || medicalReviewTarget.value || aiReviewTarget.value || noteVisible.value || planVisible.value || collaborationEditing.value) return;
  const epoch = ++workflowEpoch, owner = summaryOwner, localPatient = selectedPatientId.value, globalPatient = workflowGlobalPatient.value, selectedTab = tab.value; let refreshNeeded = false;
  const owned = () => epoch === workflowEpoch && workflowTarget.value?.epoch === epoch && owner === summaryOwner && owns(owner) && localPatient === selectedPatientId.value && globalPatient === workflowGlobalPatient.value && selectedTab === tab.value;
  workflowTarget.value = { epoch, recordId: Number(item.sourceId), patientId: Number(item.patientId), patientName: typeof item.patientName === 'string' ? item.patientName : '',
    changed: payload => { if (owned() && payload && Object.keys(payload).length === 3 && payload.recordId === Number(item.sourceId) && ['SOURCE', 'DOCTOR'].includes(payload.channel) && Number.isSafeInteger(payload.decisionVersion) && payload.decisionVersion > 0) refreshNeeded = true; },
    viewState: payload => { if (owned() && payload && Object.keys(payload).length === 2 && typeof payload.locked === 'boolean' && typeof payload.dirty === 'boolean') Object.assign(workflowViewState, payload); },
    closed: payload => { if (!owned() || !payload || Object.keys(payload).length !== 1 || typeof payload.retired !== 'boolean') return; const refresh = refreshNeeded && !payload.retired; refreshNeeded = false; retireReviewWorkflow(); if (refresh) void loadAll(); }
  };
}
watch([tab, workflowGlobalPatient], retireReviewWorkflow, { flush: 'sync' });
function workflowStorageChanged(event) { if (event.key === 'currentPatientId') retireReviewWorkflow(); }
onMounted(() => { window.addEventListener('current-patient-change', retireReviewWorkflow); window.addEventListener('storage', workflowStorageChanged); });
onUnmounted(() => { retireReviewWorkflow(); window.removeEventListener('current-patient-change', retireReviewWorkflow); window.removeEventListener('storage', workflowStorageChanged); });
const permissionMenus = inject('userMenus', ref([])), route = useRoute();
let contextEpoch=0, summaryEpoch=0, dialogEpoch=0, disposed=false, summaryOwner=null;
const permissionKey = () => JSON.stringify(readPermissionCache());
const menuKey = () => JSON.stringify(permissionMenus.value);
const captureOwner = () => ({ auth: captureAuthSession(), actorId: localStorage.getItem('userId'), permission: permissionKey(), menus: menuKey(), route: route.fullPath });
const owns = owner => !disposed && !!owner && isAuthSessionCurrent(owner.auth) && owner.actorId === localStorage.getItem('userId') && owner.permission === permissionKey() && owner.menus === menuKey() && owner.route === route.fullPath;
const objectRow = value => value !== null && typeof value === 'object' && !Array.isArray(value);
const safeId = value => (typeof value === 'number' || typeof value === 'string' && /^[1-9]\d*$/.test(value)) && Number.isSafeInteger(Number(value)) && Number(value) > 0;
const validRows = rows => Array.isArray(rows) && rows.every(objectRow);
function retirePatientContext() {
  retireReviewWorkflow();
  contextEpoch++; dialogEpoch++; reviewTargetEpoch.value++; reviewCompleted.value=null; notes.value=[]; plans.value=[]; contextState.value='idle';
  medicalReviewTarget.value=null; aiReviewTarget.value=null; activePatient.value=null; noteVisible.value=false; planVisible.value=false;
  Object.assign(noteForm,{noteType:'FOLLOW_UP',visibility:'CARE_TEAM',noteText:''});
  Object.assign(planForm,{title:'',planType:'FOLLOW_UP',targetDate:'',instructions:''});
}
function retireWorkspace() {
  query.value = ''; criticalOnly.value = false; tab.value = 'reviews';
  summaryEpoch++; summaryOwner=null; summary.value={}; patients.value=[]; reviews.value=[]; summaryState.value='idle'; loading.value=false;
  retirePatientContext(); selectedPatientId.value=null;
}
function metricValue(key) {
  const value=summary.value[key];
  return summaryState.value==='ready' && Number.isSafeInteger(value) && value>=0 ? value : summaryState.value==='loading' || summaryState.value==='idle' ? '—' : 'Unavailable';
}
async function loadAll() {
  if(disposed)return;
  const epoch=++summaryEpoch;
  summary.value={}; patients.value=[]; reviews.value=[]; retirePatientContext();
  const owner=captureOwner(); summaryOwner=owner; summaryState.value='loading'; loading.value=true;
  if(!owns(owner)){retireWorkspace();return}
  // These existing wrappers do not forward auth/signal options. Ownership below
  // retires local state; it does not cancel transport or suppress global errors.
  try {
    const res=await getDoctorSummary();
    if(epoch!==summaryEpoch)return;
    if(!owns(owner)){retireWorkspace();return}
    const data=res?.data;
    if(res?.code!==200 || !objectRow(data) || !validRows(data.patients) || !data.patients.every(p=>safeId(p.id)) || !validRows(data.reviewQueue) || !data.reviewQueue.every(r=>['MEDICAL_RECORD','AI_ANALYSIS'].includes(r.sourceType) && safeId(r.sourceId) && safeId(r.patientId)))throw new Error('Invalid workspace response');
    summary.value=data; patients.value=data.patients; reviews.value=data.reviewQueue; summaryState.value='ready';
    if (!currentRow.value) {
      selectedPatientId.value = patients.value.find(p => String(p.id) === String(workflowGlobalPatient.value))?.id ?? patients.value[0]?.id ?? null;
    }
    if (!currentRow.value && patientTool.value) tab.value = 'reviews';
    await loadPatientContext();
  } catch {
    if(epoch===summaryEpoch && owns(owner)){summary.value={};patients.value=[];reviews.value=[];retirePatientContext();selectedPatientId.value=null;summaryState.value='error'}
  } finally {
    if(epoch===summaryEpoch){if(!owns(owner))retireWorkspace();else loading.value=false}
  }
}
async function loadPatientContext() {
  retirePatientContext();
  const epoch=contextEpoch, patientId=selectedPatientId.value, owner=captureOwner();
  if(!owns(summaryOwner)){retireWorkspace();return}
  if(!safeId(patientId) || summaryState.value!=='ready' || !patients.value.some(p=>String(p.id)===String(patientId)))return;
  if(!owns(owner))return;
  contextState.value='loading';
  try {
    const [n,p]=await Promise.all([getDoctorNotes(patientId),getDoctorPlans(patientId)]);
    if(epoch!==contextEpoch || patientId!==selectedPatientId.value)return;
    if(!owns(owner)){retireWorkspace();return}
    if(n?.code!==200 || p?.code!==200 || !validRows(n.data) || !validRows(p.data))throw new Error('Invalid patient context');
    notes.value=n.data; plans.value=p.data; contextState.value='ready';
  } catch {
    if(epoch===contextEpoch && patientId===selectedPatientId.value && owns(owner)){notes.value=[];plans.value=[];contextState.value='error'}
  } finally { if(epoch===contextEpoch && !owns(owner))retireWorkspace() }
}
function ownsPatientRow(row) { if(!owns(summaryOwner)){retireWorkspace();return false}return summaryState.value==='ready' && patients.value.includes(row) && safeId(row?.id) }
function reviewPresentation(item) {
  const value=medicalReviewPresentation(item.reviewSummary, 'en');
  const known=value.mode==='NONE' || value.mode==='PARTICIPANT' || value.mode==='UNAVAILABLE';
  const consistent=item.reviewChannel==='LEGACY' ? value.mode==='NONE' || value.mode==='UNAVAILABLE' : item.reviewChannel==='DOCTOR' && value.mode==='PARTICIPANT' && ['DOCTOR_ONLY','BOTH'].includes(value.participation) && ['PENDING','APPROVED','REJECTED'].includes(item.reviewSummary?.doctor?.state);
  const mismatch=known && (item.reviewSummary?.qualificationSemantics!=='CURRENT_CHECK' || !consistent);
  if(mismatch)return {...value,sourceText:'Current review information does not match this workload view. Reload the source to check current eligibility.',doctorText:'',sourceActorText:'',doctorActorText:'',automaticText:'Automatic-analysis qualification could not be verified',automaticTone:'info',mismatch:true,legacyEntry:false};
  return {...value,mismatch:false,legacyEntry:item.reviewChannel==='LEGACY' && value.mode==='NONE'};
}
function reviewCategory(item) { return item.reviewChannel==='LEGACY' ? 'Legacy review task' : item.reviewChannel==='DOCTOR' ? 'DOCTOR review task' : 'Current review information' }
function reviewAction(item) { return item.sourceType!=='MEDICAL_RECORD' || reviewPresentation(item).legacyEntry ? 'View and review' : 'View source' }
function verificationLabel(value) { return ({REVIEW_REQUIRED:'Review required',VERIFIED:'Verified',APPROVED:'Approved',REJECTED:'Rejected'})[value] || 'Unavailable' }
function selectPatient(row){if(!ownsPatientRow(row))return;if(collaborationEditing.value){ElMessage.warning('Close the collaboration editor or plan detail before switching patients.');return}selectedPatientId.value=row.id;activePatient.value=row;showWork('notes');loadPatientContext()}
function openNote(row){if(!ownsPatientRow(row))return;if(collaborationEditing.value){ElMessage.warning('Close the collaboration editor or plan detail before switching patients.');return}selectedPatientId.value=row.id;loadPatientContext();dialogEpoch++;activePatient.value=row;Object.assign(noteForm,{noteType:'FOLLOW_UP',visibility:'CARE_TEAM',noteText:''});noteVisible.value=true}
function openPlan(row){if(!ownsPatientRow(row))return;if(collaborationEditing.value){ElMessage.warning('Close the collaboration editor or plan detail before switching patients.');return}selectedPatientId.value=row.id;loadPatientContext();dialogEpoch++;activePatient.value=row;Object.assign(planForm,{title:'',planType:'FOLLOW_UP',targetDate:'',instructions:''});planVisible.value=true}
async function submitNote(){if(saving.value)return;if(!noteForm.noteText.trim()){ElMessage.warning('Enter a clinical note.');return}const epoch=dialogEpoch,patientId=selectedPatientId.value;saving.value=true;try{await saveDoctorNote({patientId,...noteForm});if(epoch!==dialogEpoch||patientId!==selectedPatientId.value||!noteVisible.value)return;ElMessage.success('Clinical note saved.');noteVisible.value=false;await loadPatientContext()}finally{saving.value=false}}
async function submitPlan(){if(saving.value)return;if(!planForm.title.trim()||!planForm.instructions.trim()){ElMessage.warning('Enter a title and instructions.');return}const epoch=dialogEpoch,patientId=selectedPatientId.value;saving.value=true;try{await saveDoctorPlan({patientId,status:'ACTIVE',...planForm});if(epoch!==dialogEpoch||patientId!==selectedPatientId.value||!planVisible.value)return;ElMessage.success('Internal care plan saved.');planVisible.value=false;await loadAll()}finally{saving.value=false}}
function openReview(item){
  aiReviewTarget.value=null;medicalReviewTarget.value=null;
  if(!owns(summaryOwner)){retireWorkspace();return}
  if(summaryState.value!=='ready' || !reviews.value.includes(item) || !safeId(item?.sourceId) || !safeId(item?.patientId))return;
  const epoch=++reviewTargetEpoch.value,owner=summaryOwner;
  reviewCompleted.value=()=>{if(epoch!==reviewTargetEpoch.value || owner!==summaryOwner || !owns(owner))return;return item.sourceType==='MEDICAL_RECORD'?reviewedMedicalRecord():reviewedAiAnalysis()};
  if(item.sourceType==='MEDICAL_RECORD'){medicalReviewTarget.value={recordId:Number(item.sourceId),patientId:item.patientId};return}
  if(item.sourceType==='AI_ANALYSIS')aiReviewTarget.value={...item};
}
async function reviewedAiAnalysis(){if(!aiReviewTarget.value || summaryState.value!=='ready' || !owns(summaryOwner))return;aiReviewTarget.value=null;await loadAll()}
async function reviewedMedicalRecord(){if(!medicalReviewTarget.value || summaryState.value!=='ready' || !owns(summaryOwner))return;medicalReviewTarget.value=null;await loadAll()}
watch(selectedPatientId,retirePatientContext,{flush:'sync'});
function sourceLabel(type){return type==='MEDICAL_RECORD'?'Imported medical record':'AI-assisted analysis'}
watch(permissionMenus,retireWorkspace,{deep:true,flush:'sync'});
watch(()=>route.fullPath,retireWorkspace,{flush:'sync'});
function storageChanged(event){if(event.key==null || [...AUTH_STORAGE_KEYS,'permissionSession','userMenus','userMenuNames','userRoleCodes'].includes(event.key))retireWorkspace()}
onMounted(()=>{window.addEventListener('auth-session-changed',retireWorkspace);window.addEventListener('auth-session-cleared',retireWorkspace);window.addEventListener('permissions-changed',retireWorkspace);window.addEventListener('storage',storageChanged);loadAll()});
onUnmounted(()=>{disposed=true;retireWorkspace();window.removeEventListener('auth-session-changed',retireWorkspace);window.removeEventListener('auth-session-cleared',retireWorkspace);window.removeEventListener('permissions-changed',retireWorkspace);window.removeEventListener('storage',storageChanged)});
</script>

<style scoped>
.doctor-page {
  max-width: 1440px;
  min-width: 0;
  margin: 0 auto;
  padding: clamp(12px, 2vw, 28px);
  color: var(--ink-950);
  container: doctor / inline-size;
}
.doctor-page h2 { margin: 0; font-size: 1.1rem; line-height: 1.45; }
.doctor-page p { margin: 0; line-height: 1.6; color: var(--ink-500); }
.doctor-page [role="alert"] { color: var(--danger); }
.doctor-page :is(button, a):focus-visible, .work-area:focus-visible {
  outline: 3px solid var(--care-600);
  outline-offset: 3px;
}
.doctor-page button:not(.el-button) {
  font: inherit;
  min-height: 44px;
  min-width: 0;
  color: var(--ink-800);
  cursor: pointer;
  overflow-wrap: anywhere;
}
.doctor-page button:disabled { cursor: default; }
.doctor-actions, .review-actions, .directory-actions, .directory-filters, .patient-readout, .work-heading {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
  min-width: 0;
}
.consultation-link {
  display: inline-flex;
  align-items: center;
  gap: .5rem;
  min-height: 44px;
  color: var(--care-700);
  font-weight: 650;
  text-decoration: none;
}
.consultation-link:hover, .patient-link:hover { text-decoration: underline; text-underline-offset: 4px; }
.doctor-page .el-icon { flex: none; font-size: 1.12em; }
.doctor-page .workload h2 { font-size: .92rem; color: var(--ink-700); }
.workload-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin: 10px 0 20px;
}
.workload-tile, .panel {
  min-width: 0;
  border-radius: 14px;
  border: 1px solid var(--line);
  background: var(--paper);
  padding: clamp(14px, 1.5vw, 22px);
}
.workload-tile {
  display: grid;
  grid-template-rows: auto 1fr auto;
  align-items: center;
  text-align: start;
  color: var(--ink-800);
  padding-block: 14px;
  position: relative;
  gap: 5px;
}
button.workload-tile::after { content: '→'; position: absolute; right: 1rem; top: 14px; color: var(--care-700); }
button.workload-tile > span { padding-right: 1.25rem; }
.workload-tile > span { display: flex; gap: .45rem; align-items: center; font-weight: 650; line-height: 1.45; }
.workload-tile > span .el-icon { color: var(--care-700); }
.workload-tile > strong { font-variant-numeric: tabular-nums; font-size: 1.9rem; line-height: 1.2; color: var(--ink-950); }
.workload-tile > small, .work-heading span, .directory-filters > span, .review-subset, .vital-time span, .patient-tools p {
  color: var(--ink-500); font-size: .875rem; line-height: 1.55;
}
.workload-tile.urgent :is(strong,.el-icon), .patient-readout strong, .critical-count { color: var(--danger); }
button.workload-tile:enabled:hover, .patient-shortcuts button:enabled:hover { background: var(--surface-hover); }
button.workload-tile[aria-pressed="true"] {
  background: var(--care-50);
  border-color: var(--care-600);
  box-shadow: inset 0 0 0 1px var(--care-600);
}
button.workload-tile.urgent[aria-pressed="true"] {
  background: var(--danger-soft); border-color: var(--danger); box-shadow: inset 0 0 0 1px var(--danger);
}
.doctor-columns {
  display: grid;
  align-items: start;
  grid-template-areas: "work patient";
  grid-template-columns: minmax(0, 1fr) minmax(16rem, 26%);
  gap: 18px;
}
.patient-tools { grid-area: patient; display: grid; gap: 12px; grid-template-columns: minmax(0,1fr); }
.patient-tools :deep(.el-select__wrapper), .directory-filters :deep(.el-input__wrapper) { min-height: 44px; }
.patient-readout, .work-heading { justify-content: space-between; overflow-wrap: anywhere; }
.patient-shortcuts { display: grid; gap: 5px; border-top: 1px solid var(--line); padding-top: 10px; }
.patient-shortcuts button, .directory-filters button {
  display: flex;
  align-items: center;
  gap: .55rem;
  padding: .65rem;
  text-align: start;
  border: 1px solid transparent;
  border-radius: 9px;
  background: transparent;
}
.patient-shortcuts button .el-icon:last-child { margin-inline-start: auto; font-size: .86em; }
.patient-shortcuts button[aria-pressed="true"] { background: var(--care-50); color: var(--care-800); font-weight: 700; }
.patient-shortcuts button:disabled:not([aria-pressed="true"]) { color: var(--disabled-text); }
.work-area { grid-area: work; min-width: 0; scroll-margin-top: 7rem; overflow-wrap: anywhere; }
.work-heading { margin: 0 0 10px; }
.review-list { padding-block: 12px; }
.review-subset { padding-bottom: 10px; }
.review-card {
  display: flex;
  align-items: flex-start;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 0;
  border-top: 1px solid var(--line);
}
.review-body { flex: 1 1 22rem; min-width: 0; }
.eyebrow { color: var(--care-700); font-size: .875rem; font-weight: 700; }
.review-card h3, .timeline h3, .plan-grid h3 { margin: 5px 0; font-size: 1rem; line-height: 1.5; }
.queue-qualification { margin-top: 12px; padding: 12px 15px; border-radius: 10px; background: var(--surface-subtle); font-size: .92rem; }
.queue-qualification p { margin-top: 5px; }
.queue-automatic { font-weight: 600; }
.queue-automatic[data-tone="success"] { color: var(--care-800); }
.review-actions { max-width: 100%; gap: 8px; }
.review-actions :deep(.el-button), .directory-actions :deep(.el-button) {
  margin: 0;
  min-height: 44px;
  height: auto;
  white-space: normal;
  max-width: 100%;
}
.directory-filters .el-input { flex: 1 1 12rem; min-width: 0; }
.directory-filters button { border-color: var(--line-strong); }
.directory-filters button[aria-pressed="true"] { color: var(--danger); border-color: var(--danger); background: var(--danger-soft); }
.directory { margin: 14px 0 0; padding: 0; list-style: none; }
.directory li { display: grid; grid-template-columns: minmax(0,1.2fr) minmax(0,1fr) auto; gap: 8px 16px; align-items: center; padding: 12px 0; border-top: 1px solid var(--line); }
.directory .patient-link { border: 0; padding: 0; text-align: start; background: transparent; color: var(--care-700); font-weight: 700; }
.critical-count { display: inline-block; border-radius: 6px; padding: 1px 7px; background: var(--danger-soft); }
.vital-time span { display: block; }
.no-matches { display: grid; justify-items: center; padding: 28px 0; }
.timeline, .plan-grid { display: grid; gap: 12px; }
.timeline article, .plan-grid article { padding: 18px; border-left: 4px solid var(--care-600); border-radius: 12px; background: var(--surface-subtle); }
.timeline p, .plan-grid p { white-space: pre-wrap; color: var(--ink-800); }
.plan-grid { grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr)); margin-top: 1rem; }
.collaboration-plans { margin: 20px 0; padding: 16px 0; border-bottom: 1px solid var(--line); }
:deep(.collaboration-plans > button), :deep(.collaboration-plans > div > button) {
  min-height: 44px;
  max-width: 100%;
  margin: 8px 12px 8px 0;
  padding: 10px 14px;
  border: 1px solid var(--care-600);
  border-radius: 8px;
  background: var(--paper);
  color: var(--care-800);
  font: inherit;
  cursor: pointer;
  overflow-wrap: anywhere;
}
@container doctor (max-width: 60rem) {
  .doctor-columns { grid-template-areas: "patient" "work"; grid-template-columns: minmax(0, 1fr); gap: 16px; }
  .patient-tools { grid-template-columns: auto minmax(0, 1fr); align-items: center; gap: 8px 14px; }
  .patient-tools :is(nav,p) { grid-column: 1 / -1; }
  .patient-shortcuts { grid-template-columns: repeat(4, minmax(0,1fr)); padding-top: 6px; }
  .patient-shortcuts button .el-icon:last-child { display: none; }
  .patient-shortcuts button { justify-content: center; background: var(--surface-subtle); }
}
@container doctor (max-width: 45rem) {
  .workload-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; margin-bottom: 12px; }
  .workload-tile { padding: 11px; gap: 4px; }
  .workload-tile strong { font-size: 1.55rem; }
  .workload-tile small, button.workload-tile::after { display: none; }
  button.workload-tile > span { padding: 0; }
  .patient-shortcuts { grid-template-columns: repeat(2, minmax(0,1fr)); }
  .directory li { grid-template-columns: minmax(0,1fr); }
  .directory-actions { justify-content: flex-start; }
  .vital-time span { display: inline-block; margin-inline-end: .6rem; }
  .review-actions { width: 100%; }
  .review-actions :deep(.el-button) { flex: 1 1 9rem; }
}
@container doctor (max-width: 26rem) {
  .doctor-actions { gap: 4px 10px; font-size: .9rem; }
  .directory-filters .el-input { flex-basis: 100%; }
  .workload-tile > span, .patient-shortcuts button { font-size: .9rem; }
  .patient-shortcuts button { gap: 6px; padding: 7px; }
}
</style>
