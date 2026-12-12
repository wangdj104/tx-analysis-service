<template>
  <section class="vq vq-panel" aria-labelledby="vq-heading">
    <header class="vq-head">
      <div>
        <h2 id="vq-heading">{{ t('title') }}</h2>
        <p v-if="patientId" class="vq-patient">{{ t('patient') }} · {{ patientName }} #{{ patientId }}</p>
      </div>
      <div v-if="showContent && !locator?.invalid && !patientMismatch && patientId" class="vq-actions">
        <button v-if="canTrack && flow.allowed('CREATE')" type="button" class="vq-primary" :disabled="flow.locked()" @click="flow.begin('CREATE')">{{ t('new') }}</button>
        <button type="button" :class="{ 'vq-primary': !canTrack }" :disabled="flow.locked()" @click="ordinary()">{{ t('manual') }}</button>
        <button v-if="ready" type="button" :disabled="flow.locked() || busy" @click="initialize">{{ t('refresh') }}</button>
      </div>
    </header>
    <p v-if="locator?.invalid" role="alert">{{ t('invalidLink') }}</p>
    <p v-else-if="!patientId">{{ t('noPatient') }}</p>
    <section v-else-if="patientMismatch" role="alert" class="vq-notice">
      <p>{{ t('patientLinkMismatch') }}</p>
      <button type="button" @click="returnToCurrentPatient">{{ t('returnToCurrentPatient') }}</button>
    </section>
    <template v-else>
      <p v-if="availability === 'loading'" role="status">{{ t('loading') }}</p>
      <p v-else-if="availability === 'denied' || availability === 'INCOMPATIBLE'" role="alert" class="vq-notice">{{ t(availability) }}</p>
      <div v-else-if="availability === 'unavailable'" class="vq-inline-error" role="alert">
        <span>{{ t('unavailable') }}</span>
        <button type="button" :disabled="flow.locked()" @click="initialize">{{ t('retryLoad') }}</button>
      </div>
      <template v-else-if="showContent">
        <div v-if="!ready" class="vq-info" role="status">
          <p>{{ t(availability) }}</p>
          <p v-if="locator?.contextType || locator?.questionId">{{ t('linkedUnavailable') }}</p>
        </div>
        <template v-else>
          <p class="vq-intro">{{ t('intro') }} <span v-if="!flow.state.capabilities?.write">{{ t('readOnly') }}</span></p>
          <details class="vq-filter">
            <summary>{{ t('context') }} · {{ selectedVisit }}</summary>
            <p>{{ t('contextHelp') }}</p>
            <div class="vq-filter-controls">
              <label>{{ t('context') }}
                <select v-model="contextType" :disabled="flow.locked()" @change="flow.loadContexts(contextType)">
                  <option v-for="type in contextTypes" :key="type" :value="type">{{ t(type) }}</option>
                </select>
              </label>
              <button type="button" :disabled="flow.locked() || flow.state.contextOptions.phase === 'loading'" @click="flow.loadContexts(contextType)">{{ t('loadContexts') }}</button>
              <button v-if="flow.state.selectedContext" type="button" :disabled="flow.locked()" @click="selectVisit(null)">{{ t('clearFilter') }}</button>
            </div>
            <p v-if="flow.state.contextOptions.phase === 'loading'" role="status">{{ t('loading') }}</p>
            <p v-else-if="flow.state.contextOptions.phase === 'unavailable'" role="alert">{{ t('unavailable') }}</p>
            <template v-else-if="flow.state.contextOptions.phase === 'loaded'">
              <p v-if="flow.state.contextOptions.fromDate">{{ flow.state.contextOptions.fromDate }} – {{ flow.state.contextOptions.toDate }}</p>
              <p v-if="!flow.state.contextOptions.items.length" class="vq-empty">{{ t('empty') }}</p>
              <article v-for="context in flow.state.contextOptions.items" :key="context.type + ':' + context.id" class="vq-visit">
                <span>{{ t(context.type) }} #{{ context.id }} · {{ context.date }} · {{ t(context.status) }}</span>
                <button type="button" :disabled="flow.locked()" @click="selectVisit(context.type,context.id)">{{ t('selectContext') }}</button>
              </article>
              <button v-if="flow.state.contextOptions.hasMore" type="button" @click="flow.loadContexts(contextType,true)">{{ t('more') }}</button>
            </template>
          </details>
          <p v-if="flow.state.contextPhase === 'loading'" role="status">{{ t('loading') }}</p>
          <div v-else-if="flow.state.contextPhase === 'unavailable'" class="vq-inline-error" role="alert">
            <span>{{ t('contextUnavailable') }}</span>
            <button type="button" @click="selectVisit(null)">{{ t('clearFilter') }}</button>
          </div>
        </template>

        <p v-if="flow.state.error && !flow.state.dialog" role="alert">{{ t(flow.state.error === 'QUESTION_LIMIT' ? 'limit' : flow.state.error === 'QUESTION_CONTEXT_CHANGED' ? 'conflict' : 'unavailable') }}</p>
        <p v-if="flow.state.commandPhase === 'saved'" role="status">{{ t('saved') }}</p>
        <p v-if="flow.state.detailPhase === 'loading'" role="status">{{ t('loading') }}</p>
        <p v-else-if="flow.state.detailPhase === 'unavailable'" role="alert">{{ t('unavailable') }}</p>
        <VisitQuestionDetail v-if="ready || !flow.state.detail?.managed" :flow="flow" @ordinary="ordinary" @close="flow.closeDetail" :can-handover="canHandover" @handover="$emit('handover',$event)" />

        <section v-for="lane in visibleLanes" :key="lane" class="vq-section" :aria-label="t(lane)">
          <h3>{{ t(lane) }}</h3>
          <p v-if="lane === 'legacy' && ready && flow.state.selectedContext" class="vq-intro">{{ t('legacyCaution') }}</p>
          <p v-if="flow.state[lane].phase === 'loading'" role="status">{{ t('loading') }}</p>
          <div v-else-if="flow.state[lane].phase === 'unavailable'" class="vq-inline-error" role="alert">
            <span>{{ t('unavailable') }}</span>
            <button type="button" :disabled="flow.locked()" @click="flow.loadPage(lane)">{{ t('retryLoad') }}</button>
          </div>
          <template v-else-if="flow.state[lane].phase === 'loaded'">
            <p v-if="!flow.state[lane].items.length" class="vq-empty">{{ t('empty') }}</p>
            <article v-for="q in flow.state[lane].items" :key="q.questionId" class="vq-card vq-question">
              <header><h4>{{ q.title }}</h4><span class="vq-status">{{ q.managed ? t(q.state) : t('legacyMark') + ' · ' + q.legacyMark }}</span></header>
              <p v-if="q.description">{{ q.description }}</p>
              <p class="vq-intro">{{ t('preview') }} · {{ t(q.answerOrigin || 'LEGACY_UNVERIFIED') }}</p>
              <p v-if="q.recordedAnswer">{{ q.recordedAnswer }}</p>
              <p v-if="q.answerRecorderId">{{ person(q.answerRecorderId) }} · {{ q.answerRecordedAt }}</p>
              <p v-if="q.professionalAnswerAvailable">{{ t('professional') }}</p>
              <p v-if="q.managed || q.followUp">{{ t('followUp') }} · {{ q.followUp || t('noNext') }}</p>
              <p v-if="q.managed && (q.followUp || q.responsibleUserId || q.followUpDueDate)">{{ t('responsible') }} · {{ q.responsibleUserId == null ? t('unassigned') : person(q.responsibleUserId,true) }} · {{ t('dueDate') }} {{ q.followUpDueDate || '—' }}</p>
              <button type="button" :disabled="flow.locked()" @click="flow.open(q.questionId,!q.managed)">{{ t('view') }}</button>
            </article>
            <div v-if="flow.state[lane].hasMore || flow.state[lane].paged" class="vq-actions">
              <button v-if="flow.state[lane].paged" type="button" :disabled="flow.locked()" @click="flow.loadPage(lane)">{{ t('first') }}</button>
              <button v-if="flow.state[lane].hasMore" type="button" :disabled="flow.locked()" @click="flow.loadPage(lane,true)">{{ t('more') }}</button>
            </div>
          </template>
        </section>
      </template>
    </template>
    <VisitQuestionActionDialog :flow="flow" />
    <section v-if="flow.state.navigationBlocked && !flow.state.dialog" role="alert"><p>{{ t('dirty') }}</p></section>
  </section>
</template>
<script setup>
import { ref, computed, watch, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useVisitQuestion } from '@/composables/useVisitQuestion'
import { contextTypes, parseQuestionRoute, questionLink, questionId } from '@/api/visitQuestion'
import { questionText as t } from '@/utils/visitQuestionCopy'
import VisitQuestionDetail from './VisitQuestionDetail.vue'
import VisitQuestionActionDialog from './VisitQuestionActionDialog.vue'
const props = defineProps({ patientId: [Number,String], patientName: String, active: { type: Boolean, default: true }, locator: Object, canHandover: Boolean })
const emit = defineEmits(['ordinary','handover'])
const contextType = ref('CARE_APPOINTMENT'), patient = computed(() => props.patientId), routeKey = computed(() => JSON.stringify(props.locator || null))
const flow = useVisitQuestion(patient,{contextKey:routeKey}), router = useRouter()
const currentPatientId = computed(() => questionId(props.patientId)), patientMismatch = computed(() => !!currentPatientId.value && !!props.locator?.patientId && Number(props.locator.patientId)!==currentPatientId.value)
const availability = computed(() => flow.state.availability)
const ready = computed(() => availability.value === 'READY')
const showContent = computed(() => flow.visibleLanes().length > 0)
const canTrack = computed(() => ready.value && (!props.locator?.contextType || flow.state.contextPhase === 'loaded'))
const visibleLanes = computed(() => flow.visibleLanes().filter(lane => flow.state[lane].phase !== 'idle'))
const busy = computed(() => flow.state.contextPhase === 'loading' || visibleLanes.value.some(lane => flow.state[lane].phase === 'loading'))
const selectedVisit = computed(() => {
  const visit = flow.state.selectedContext
  return visit ? [t(visit.type) + ' #' + visit.id, visit.date, t(visit.status)].filter(Boolean).join(' · ') : t('none')
})
let generation = 0
async function initialize() {
  if (!flow.protectNavigation() || flow.locked()) return
  const run = ++generation
  if (!props.active || !props.patientId || props.locator?.invalid) return
  if (props.locator?.patientId && Number(props.locator.patientId)!==Number(props.patientId)) { flow.clear(); flow.state.error='QUESTION_IDENTITY_INVALID'; return }
  if (props.locator?.contextType) await flow.selectContext(props.locator.contextType,props.locator.contextId)
  else { await flow.load(); if (run!==generation || flow.state.availability!=='READY') return; if(props.locator?.questionId) await flow.open(props.locator.questionId) }
}
watch([patient,()=>props.active,routeKey],()=>{generation++;flow.clear();if(props.active)initialize()},{immediate:true,flush:'sync'})
function ordinary(row) { if(!flow.protectNavigation())return;emit('ordinary',row || null) }
function selectVisit(type, id) {
  if (!flow.protectNavigation() || flow.locked()) return
  const target=type ? questionLink(props.patientId,type,id) : `/care?patientId=${props.patientId}&tab=questions`
  if(JSON.stringify(parseQuestionRoute(target))===routeKey.value)return initialize()
  flow.clear();return router.replace(target)
}
function returnToCurrentPatient() { if (currentPatientId.value && patientMismatch.value) return selectVisit(null) }
function person(id,responsible=false) {return `${Number(id)===Number(flow.state.capabilities?.actorId)?t('me'):responsible?t('currentResponsible'):t('recorder')} (${t('account')} ${id})`}
const removeGuard = router.beforeEach((to) => {
  const locator = parseQuestionRoute(to.fullPath)
  // 身份或精确就诊切换立即清除，普通离开当前上下文才询问是否放弃草稿。
  if (locator && (locator.invalid || Number(locator.patientId)!==Number(props.patientId) || JSON.stringify(locator)!==routeKey.value)) { generation++;flow.clear();return true }
  return flow.protectNavigation()
})
function beforeUnload(event) {if(flow.dirty()){event.preventDefault();event.returnValue=''}}
window.addEventListener('beforeunload',beforeUnload)
onUnmounted(()=>{generation++;removeGuard();window.removeEventListener('beforeunload',beforeUnload)})
defineExpose({ flow, refresh:initialize, protectNavigation:flow.protectNavigation, open:flow.open })
</script>
<style>
/* 复用六种外观的语义颜色；状态同时使用文字，不借颜色暗示医疗结论。 */
.vq{color:var(--ink-950);min-width:0;max-width:100%;overflow-wrap:anywhere;line-height:1.65}.vq *{box-sizing:border-box}.vq h2,.vq h3,.vq h4,.vq h5{line-height:1.45}.vq h4,.vq h5{font-size:1rem}.vq p,.vq dd{white-space:pre-wrap;overflow-wrap:anywhere}.vq-card{border:1px solid var(--line);border-radius:12px;background:var(--paper);padding:16px;margin:14px 0;min-width:0}.vq-notice{border:1px solid var(--warning);background:var(--surface-subtle);padding:12px;border-radius:8px}.vq-status{font-weight:650;color:var(--info)}.vq button,.vq a,.vq summary{min-height:44px;display:inline-flex;align-items:center;justify-content:center;max-width:100%;white-space:normal;overflow-wrap:anywhere;line-height:1.5;padding:9px 14px;cursor:pointer}.vq button{border:1px solid var(--line);border-radius:8px;background:var(--paper);color:var(--ink-950);font:inherit}.vq :is(button,input,select,textarea):focus-visible{outline:3px solid var(--info);outline-offset:2px}.vq button:disabled{opacity:.6;cursor:default}.vq-actions{display:flex;gap:10px;flex-wrap:wrap;margin-top:14px}.vq label{display:flex;flex-direction:column;gap:6px;margin:12px 0}.vq input,.vq select,.vq textarea{font:inherit;color:var(--ink-950);background:var(--paper);border:1px solid var(--line);border-radius:6px;padding:10px;width:100%;min-height:44px;max-width:100%}.vq textarea{resize:vertical}.vq .vq-check{flex-direction:row;align-items:center;min-height:44px}.vq input[type=checkbox]{width:22px;height:22px;min-height:22px;flex-shrink:0}.vq fieldset{border:0;padding:0;margin:0;min-width:0}.vq .vq-error{color:var(--danger);margin-top:4px}.vq dl{display:grid;grid-template-columns:minmax(100px,1fr) minmax(0,3fr);gap:8px}.vq dd{margin:0;min-width:0}.vq pre{font:inherit;white-space:pre-wrap;overflow-wrap:anywhere;word-break:break-word}.vq-section{margin-top:24px}.care-senior .vq{font-size:20px}.care-senior .vq :is(button,a,summary,input,select,textarea){min-height:48px;min-inline-size:48px;font-size:inherit}.care-senior .vq input[type=checkbox]{min-height:24px}.vq-form{max-width:100%}@media(max-width:600px){.vq-actions{display:grid;grid-template-columns:minmax(0,1fr)}.vq-actions button{width:100%}.vq dl{grid-template-columns:minmax(0,1fr)}.vq-card{padding:12px}.vq-form footer{display:grid;grid-template-columns:1fr}.vq-form label{min-width:0}}
</style>

<style scoped>
.vq-panel { display: grid; grid-template-columns: minmax(0, 1fr); gap: 14px; }
.vq-panel :is(h2, h3, h4, p) { margin: 0; }
.vq-panel h2 { font-size: 1.2em; }
.vq-panel h3 { font-size: 1.05em; }
.vq-head, .vq-question header, .vq-visit, .vq-inline-error, .vq-filter-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 16px;
}
.vq-head, .vq-question header, .vq-visit { justify-content: space-between; }
.vq-head > div, .vq-question header > *, .vq-visit > * { min-width: 0; }
.vq-head .vq-actions { margin: 0; }
.vq-panel .vq-primary { color: var(--on-accent); background: var(--care-700); border-color: var(--care-700); }
.vq-intro, .vq-patient, .vq-empty, .vq-filter p { color: var(--ink-500); }
.vq-panel .vq-info, .vq-panel .vq-empty {
  border-radius: 10px;
  padding: 12px 16px;
  background: var(--surface-subtle);
}
.vq-panel .vq-info { color: var(--info); background: var(--info-soft); }
.vq-filter { min-width: 0; padding: 0 14px; border: 1px solid var(--line); border-radius: 10px; }
.vq-filter summary { display: list-item; text-align: start; padding: 10px 0; color: var(--care-700); font-weight: 650; }
.vq-filter[open] { padding-bottom: 14px; }
.vq-filter-controls { align-items: flex-end; margin: 10px 0; }
.vq-filter-controls label { flex: 1 1 14rem; min-width: 0; margin: 0; }
.vq-visit { border-top: 1px solid var(--line); padding: 10px 0; }
.vq-inline-error { color: var(--danger); }
.vq-panel .vq-section { margin: 0; display: grid; gap: 10px; grid-template-columns: minmax(0, 1fr); }
.vq-panel .vq-question { margin: 0; display: grid; gap: 8px; grid-template-columns: minmax(0, 1fr); }
.vq-question button { justify-self: start; }
.vq-panel .vq-section .vq-actions { margin: 0; }
@media (max-width: 600px) {
  .vq-head, .vq-head .vq-actions, .vq-question button, .vq-filter-controls > * { width: 100%; }
  .vq-panel { gap: 12px; }
}
</style>
