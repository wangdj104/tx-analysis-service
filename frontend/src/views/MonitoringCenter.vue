<template>
  <main class="monitoring-page">
    <WorkspacePageHeader description="Review items that need attention, then explore trends and detailed records." eyebrow="HEALTH MONITORING">
      <template #title>{{ snapshot.patient?.name ? `${snapshot.patient.name}'s health overview` : 'Health overview' }}</template>
      <template v-if="patientId && !accessDenied" #actions><div class="monitoring-controls" aria-label="Monitoring controls">
        <label class="control-field">
          <span>Overview range</span>
          <el-select v-model="days" class="range-select" aria-label="Overview time range" @change="loadSnapshot()">
            <el-option label="Last 7 days" :value="7" />
            <el-option label="Last 30 days" :value="30" />
            <el-option label="Last 90 days" :value="90" />
          </el-select>
        </label>
        <label class="control-field control-field--switch">
          <span>Auto-refresh</span>
          <el-tooltip popper-class="monitoring-auto-refresh-tooltip" :trigger="['hover', 'focus']" :popper-options="{ modifiers: [{ name: 'preventOverflow', options: { padding: 8 } }] }" :content="autoRefresh ? 'Check for new records every 30 seconds' : 'Automatic refresh is off'">
            <el-switch v-model="autoRefresh" inline-prompt active-text="On" inactive-text="Off" @change="resetTimer" />
          </el-tooltip>
        </label>
        <el-button v-if="!loadError" class="refresh-button" :loading="loading" @click="loadSnapshot()"><el-icon><Refresh /></el-icon>Refresh</el-button>
      </div></template>
    </WorkspacePageHeader>

    <el-alert v-if="!patientId" title="Select a patient from the header to view monitoring data." type="warning" :closable="false" show-icon />

    <template v-if="patientId">
      <div v-if="loadError" role="alert" class="read-state read-state--error">
        <p>{{ loadError }}</p>
        <p v-if="hasSnapshot" data-testid="monitoring-stale">Showing the last successful results. Data may be stale. Last successful read: {{ formatDateTime(lastSuccessAt) }}</p>
        <el-button v-if="ownsReaderSession()" data-testid="retry-monitoring" :loading="loading" @click="loadSnapshot()">Retry</el-button>
      </div>
      <p v-if="loading && !hasSnapshot" role="status" class="read-state">Loading monitoring data…</p>
      <template v-if="hasSnapshot">
      <section class="status-hero" :class="`status-hero--${statusTone}`" v-loading="loading && !snapshot.generatedAt">
        <div class="status-orb"><el-icon :size="34"><component :is="statusIcon" /></el-icon></div>
        <div class="status-copy">
          <span class="status-label">{{ot('legacyOverview')}}</span>
          <h2>{{snapshot.overallStatus==='STABLE'?ot('legacyStable'):snapshot.statusLabel}}</h2>
          <p>{{ primarySuggestion }}</p>
        </div>
        <div class="status-side">
          <div class="status-meta">
            <span role="status"><i></i>{{ loading ? 'Refreshing overview…' : loadError ? 'Last successful results' : (autoRefresh ? 'Refreshes every 30 seconds' : 'Manual refresh') }}</span>

          </div>
          <div v-if="canOpen('/bp-self-monitor') || canOpen('/family-health?tab=today')" class="status-actions">
            <el-button v-if="canOpen('/bp-self-monitor')" type="primary" @click="$router.push('/bp-self-monitor')">Record health data</el-button>
            <el-button v-if="canOpen('/family-health?tab=today')" type="primary" plain @click="$router.push('/family-health?tab=today')">View today's plan</el-button>
          </div>
        </div>
      </section>

      <nav class="illustrated-shortcuts" aria-label="Common health features">
        <router-link v-for="item in illustratedShortcuts" :key="item.path" :to="item.path" class="illustrated-shortcut">
          <img :src="item.image" width="116" height="77" alt="" decoding="async" />
          <span><strong>{{ item.label }}</strong><small>{{ item.description }}</small></span>
        </router-link>
      </nav>

      <p v-if="todayTasks.some(task => task.nextAction)" role="status" class="workflow-metric-limit">Collaborative medication follow-up is excluded from this legacy completion rate. A recorded fact or ended follow-up does not establish safety.</p>
      <section class="monitor-metrics">
        <article class="monitor-metric">
          <span class="monitor-metric__icon monitor-metric__icon--alert"><el-icon><Bell /></el-icon></span>
          <div><strong>{{ metrics.activeAlertCount ?? 0 }}</strong><span>active alerts</span><small>{{ metrics.criticalAlertCount || 0 }} critical</small></div>
        </article>
        <article class="monitor-metric">
          <span class="monitor-metric__icon"><el-icon><CircleCheck /></el-icon></span>
          <div><strong>{{ metrics.completedTaskCount ?? 0 }}/{{ metrics.todayTaskCount ?? 0 }}</strong><span>today's tasks</span><small>{{ metrics.adherenceRate ?? 0 }}% completed</small></div>
        </article>
        <article class="monitor-metric">
          <span class="monitor-metric__icon"><el-icon><DataLine /></el-icon></span>
          <div><strong>{{ metrics.dataCompleteness ?? 0 }}%</strong><span>{{ot('categories')}}</span><small>{{ot('legacyRule')}}</small></div>
        </article>
        <article class="monitor-metric">
          <span class="monitor-metric__icon"><el-icon><Clock /></el-icon></span>
          <div><strong class="monitor-metric__time">{{formatDateTime(snapshot.generatedAt)}}</strong><span>{{ot('generated')}}</span></div>
        </article>
      </section>

      <nav class="monitoring-section-nav" aria-label="Monitoring sections">
        <a href="#monitoring-alerts" @click.prevent="focusSection('monitoring-alerts')">Alerts</a>
        <a href="#monitoring-trends" @click.prevent="focusSection('monitoring-trends')">Trends</a>
        <a href="#monitoring-tasks" @click.prevent="focusSection('monitoring-tasks')">Tasks</a>
      </nav>

      <section class="signal-grid">
        <article v-for="signal in displaySignals" :key="signal.key" class="signal-card" :class="`signal-card--${signalTone(signal.original && signal.status==='NORMAL'?'UNASSESSED':signal.status)}`">
          <header><span>{{ signal.label }}</span><em><i></i>{{ signal.statusLabel }}</em></header>
          <p v-if="signal.original">{{ot('windowLatest')}} {{measurementContext.from}} – {{measurementContext.to}}</p><div class="signal-value">{{ signal.value }} <small>{{ signal.unit }}</small></div>
          <p v-if="signal.original && signal.key==='glucose'">{{signal.period || ot('periodUnknown')}}</p><p v-if="signal.original" class="mr-quality" data-testid="measurement-quality">{{signal.issues.join(' · ')}} {{ot('unassessed')}}</p><footer><span>{{signal.freshnessText}}</span><span>{{signal.original?signal.rawTime:shortDateTime(signal.updatedAt)}}</span></footer>
        </article>
      </section>

      </template>
      <!-- 原始测量和趋势独立鉴权，概览未就绪或刷新时也保留正在编辑的更正。 -->
      <MeasurementCorrectionEntry :patient-id="patientId" :patient-name="currentPatientName" :key="route.fullPath" :onChanged="bindSnapshotChanged()" />
      <TrustedMeasurementTrend :patient-id="patientId" :patient-name="currentPatientName" :key="route.fullPath" :onChanged="bindSnapshotChanged()" />
      <template v-if="hasSnapshot">
      <section class="monitoring-main-grid">
        <div class="monitoring-primary-column">
          <article class="monitor-panel trend-panel measurement-read-model">
            <h2 id="monitoring-trends" tabindex="-1" class="monitor-section-heading">{{ot('originalTitle')}}</h2><p>{{ot('rawChartHelp')}}</p>
            <button type="button" data-action="toggle-monitoring-original" :aria-expanded="rawOpen" @click="rawOpen=!rawOpen">{{ot(rawOpen?'close':'open')}}</button>
            <template v-if="rawOpen"><OriginalMeasurementPageStatus :state="raw.state" @refresh="raw.refresh()" @retry="raw.refresh({keepPosition:true})" @next="raw.next()" @previous="raw.previous()" />
            <div v-if="raw.state.phase==='ready' && raw.state.items.length" class="mr-table-wrap" tabindex="0" role="region" :aria-label="ot('originalTitle')"><table data-testid="monitoring-trend-data"><caption>{{ot('pageScope')}}</caption><thead><tr><th>{{ot('originalTime')}}</th><th>{{ot('BP')}}</th><th>{{ot('GLUCOSE')}}</th><th>{{ot('source')}}</th></tr></thead><tbody><tr v-for="row in raw.state.items" :key="row.id"><th>{{selfTime(row)}}</th><td>{{selfBp(row)}}</td><td>{{selfGlucose(row)}}</td><td>#{{row.id}} · {{row.measurePeriod || ot('periodUnknown')}}<p>{{originalIssues(row).join(' · ')}}</p></td></tr></tbody></table></div></template>
          </article>

          <article class="monitor-panel task-panel">
            <header class="panel-head panel-head--compact"><div><span class="panel-kicker">Care plan</span><h2 id="monitoring-tasks" tabindex="-1" class="monitor-section-heading">Today's tasks</h2></div><span class="panel-count">{{ todayTasks.length }} items</span></header>
            <div v-if="todayTasks.length" class="task-list">
              <article v-for="task in todayTasks" :key="`${task.taskType}-${task.id}`" class="task-item" :class="{ 'task-item--done': isTaskDone(task), 'task-item--workflow': !!task.nextAction }">
                <span class="task-time">{{ timeOnly(task.scheduledAt) }}</span>
                <span class="task-icon"><el-icon><component :is="task.taskType === 'MEDICATION' ? 'FirstAidKit' : 'Calendar'" /></el-icon></span>
                <div :class="{ 'workflow-task-copy': !!task.nextAction }"><strong>{{ task.title }}</strong><p v-if="!task.nextAction">{{ task.dosage || task.description || taskTypeText(task.taskType) }}</p><span v-if="task.nextAction" role="status" class="workflow-task-truth">{{ medicationText(task.followUpState) }} · {{ medicationText(task.followUpKind) }} · {{ medicationText(task.status) }}</span></div>
                <el-tag v-if="!task.nextAction" :type="taskTagType(task.status)" effect="light">{{ taskStatusText(task.status) }}</el-tag>
                <router-link v-if="task.nextAction" class="workflow-task-link" :to="{ path: '/medication', query: { patientId, ...(task.executionId ? { executionId: task.executionId } : {}) } }">{{ medicationText('intakeTitle') }}</router-link>
                <el-button v-if="!task.nextAction && task.taskType === 'MEDICATION' && ['PENDING','MISSED','SNOOZED'].includes(task.status)" :disabled="loading || !!loadError" size="small" type="primary" @click="completeMedication(task)">Mark as taken</el-button>
                <el-button v-if="task.taskType === 'DIALYSIS' && canOpen('/family-health?tab=schedule')" size="small" @click="$router.push('/family-health?tab=schedule')">Manage schedule</el-button>
              </article>
            </div>
            <div v-else class="simple-empty">No tasks need attention today</div>
          </article>

          <article class="monitor-panel event-panel">
            <header class="panel-head panel-head--compact"><div><span class="panel-kicker">Health timeline</span><h2>Recent events</h2></div><el-button v-if="canOpen('/family-health?tab=timeline')" text type="primary" @click="$router.push('/family-health?tab=timeline')">Record an event</el-button></header>
            <div v-if="recentEvents.length" class="event-list">
              <article v-for="event in recentEvents.slice(0, 7)" :key="`${event.sourceType}-${event.id}`" class="event-item">
                <span class="event-dot"></span>
                <div><strong>{{ event.title || eventTypeText(event.type) }}</strong><p>{{ event.summary || 'No additional details' }}</p><small>{{ event.date }} {{ event.time || '' }} · {{ eventTypeText(event.type) }}</small></div>
              </article>
            </div>
            <div v-else class="simple-empty">No health events</div>
          </article>
        </div>

        <article class="monitor-panel alert-panel">
          <header class="panel-head panel-head--compact">
            <div><span class="panel-kicker">Risk review</span><h2 id="monitoring-alerts" tabindex="-1" class="monitor-section-heading">Active alerts</h2></div>
            <el-button text type="primary" :loading="checking" :disabled="loading || !!loadError" @click="runCheck">Run checks</el-button>
          </header>
          <div class="alert-list-summary"><span data-testid="alert-count">Showing {{ shownAlerts.length }} / {{ activeAlerts.length }} loaded alerts</span><router-link v-if="canViewAllAlerts" :to="allAlertsRoute" data-testid="view-all-alerts">View all alerts</router-link></div>
          <p class="alert-source-note">Current medical-source information is shown where supplied; recorded alert counts are unchanged</p>
          <div v-if="activeAlerts.length" class="alert-list">
            <article v-for="alert in shownAlerts" :key="alert.id" class="alert-row" :class="`alert-row--${(alert.level || 'INFO').toLowerCase()}`">
              <span class="alert-level">{{ alertLevel(alert.level) }}</span>
              <div class="alert-row__body"><strong>{{ alert.title || 'Abnormal health indicator' }}</strong><p>{{ alert.value || 'Review the detailed record' }}</p><small>{{ formatDateTime(alert.triggeredAt) }}</small><section class="alert-source-facts"><b>Recorded alert</b><p v-for="(line, lineIndex) in alertSourceLines(alert)" :key="lineIndex">{{ line }}</p></section></div>
              <div class="alert-actions">
                <el-button v-if="alert.status === 'PENDING'" :disabled="loading || !!loadError" size="small" @click="acknowledgeAlert(alert)">Confirm</el-button>
                <el-button :disabled="loading || !!loadError" size="small" type="primary" plain @click="resolveAlert(alert)">Resolve</el-button>
              </div>
            </article>
          </div>
          <div v-else class="safe-empty"><el-icon :size="30"><CircleCheckFilled /></el-icon><strong>No active alerts</strong><span>Keep recording your data; abnormal changes will appear here.</span></div>
        </article>
      </section>

      <section class="care-guidance">
        <header><el-icon><Opportunity /></el-icon><div><strong>{{ot('legacySuggestions')}}</strong><span>Automatically generated from monitoring data for health-management reference only.</span></div></header>
        <ol><li v-for="item in snapshot.careSuggestions || []" :key="item">{{ item }}</li></ol>
      </section>
      </template>
    </template>
  </main>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import { computed, inject, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import TrustedMeasurementTrend from '@/components/measurement-read-model/TrustedMeasurementTrend.vue'
import MeasurementCorrectionEntry from '@/components/measurement-read-model/MeasurementCorrectionEntry.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Bell, Calendar, CircleCheck, CircleCheckFilled, Clock, DataLine,
  FirstAidKit, Opportunity, Refresh, WarningFilled
} from '@element-plus/icons-vue'
import {monitoringSnapshotBounded} from '@/api/originalMeasurements'
import {useOriginalMeasurementPage} from '@/composables/useOriginalMeasurementPage'
import OriginalMeasurementPageStatus from '@/components/measurement-read-model/OriginalMeasurementPageStatus.vue'
import {originalText as ot} from '@/utils/originalMeasurementCopy'
import {selfTime,selfBp,selfGlucose,originalIssues,boundedMeasurementContext} from '@/utils/originalMeasurementPresentation'
import { acknowledge, checkThresholds, resolve } from '@/api/alert'
import { actionIntake } from '@/api/familyHealth'
import { medicationText } from '@/utils/medicationExecutionCopy'
import { useCurrentPatient } from '@/composables/useCurrentPatient'
import {readPermissionCache,captureAuthSession,isAuthSessionCurrent} from '@/utils/authSession'
import { canAccessWorkspace, resolveWorkspaceEntry } from '@/utils/workspaceAccess'
import healthJournalSmall from '@/assets/illustrations/health-journal-small.webp'
import medicationCareSmall from '@/assets/illustrations/medication-care-small.webp'
import dialysisCareSmall from '@/assets/illustrations/dialysis-care-small.webp'
import recordsCareSmall from '@/assets/illustrations/records-care-small.webp'


const route = useRoute()
const userMenus = inject('userMenus', ref([]))
const { currentPatientId, currentPatientName } = useCurrentPatient()
const patientId = computed(() => currentPatientId.value)
const snapshot = ref({ signals: [], activeAlerts: [], todayTasks: [], recentEvents: [], careSuggestions: [], metrics: {} })
const loading = ref(false)
const checking = ref(false)
const days = ref(7)
const loadError = ref('')
const accessDenied = ref(false)
const lastSuccessAt = ref('')
const hasSnapshot = computed(() => !!lastSuccessAt.value)
const rawOpen=ref(false);
const measurementContext=computed(()=>snapshot.value.measurementContext||null);
const raw=useOriginalMeasurementPage(patientId,computed(()=>({sourceType:'BP_SELF_MONITOR',from:measurementContext.value?.from,to:measurementContext.value?.to})),computed(()=>rawOpen.value&&!!measurementContext.value));
// 最新卡只取服务器窗口内各指标原记录，旧信号仅保留为带来源的历史规则提示。
const displaySignals=computed(()=>{
  if(!measurementContext.value)return [];
  const signals=snapshot.value.signals||[];
  const originals=['bloodPressure','glucose'].map(key=>{
    const legacy=signals.find(signal=>signal.key===key),metric=key==='bloodPressure'?'BP':'GLUCOSE';
    const row=measurementContext.value[metric==='BP'?'latestBloodPressure':'latestGlucose'];
    return {...legacy,key,label:legacy?.label||ot(metric),status:legacy?.status||'UNASSESSED',original:true,
      value:row?(metric==='BP'?selfBp(row):selfGlucose(row)):ot('noReading'),unit:'',updatedAt:null,
      rawTime:row?selfTime(row):ot('noTime'),period:row?.measurePeriod,freshnessText:ot('localTime'),issues:originalIssues(row,metric),
      statusLabel:legacy?ot('legacyRule')+' · '+(legacy.status==='NORMAL'?ot('legacyNormal'):legacy.statusLabel):ot('unassessed')};
  });
  return [...originals,...signals.filter(signal=>!['bloodPressure','glucose'].includes(signal.key))];
});
const measurementNeedsReview=computed(()=>displaySignals.value.some(signal=>signal.original&&signal.issues.length));

function focusSection(id) {
  const target = document.getElementById(id)
  if (!target) return
  const toolbar = document.querySelector?.('.workspace-topbar')
  const clearance = () => {
    const bounds = toolbar?.getBoundingClientRect()
    return bounds ? Math.max(0, bounds.bottom) + 16 : 88
  }
  target.style?.setProperty('scroll-margin-top', `${clearance()}px`)
  target.scrollIntoView({ behavior: 'auto', block: 'start' })
  // Measure again after scrolling: the real toolbar may have reached its sticky position.
  const requiredTop = clearance()
  if (target.getBoundingClientRect?.().top < requiredTop) {
    target.style?.setProperty('scroll-margin-top', `${requiredTop}px`)
    target.scrollIntoView({ behavior: 'auto', block: 'start' })
  }
  target.focus({ preventScroll: true })
}

const shownAlerts = computed(() => activeAlerts.value.slice(0, 8))
const allAlertsRoute = computed(() => ({ path: '/health-analysis', query: { tab: 'alert', patientId: patientId.value } }))
function canOpen(path) {
  const { menuPaths = [], roleCodes = [] } = readPermissionCache() || {}
  return canAccessWorkspace(path, menuPaths, roleCodes)
}
const canViewAllAlerts = computed(() => canOpen('/health-analysis?tab=alert'))
const autoRefresh = ref(true)
let timer = null
let snapshotRequestEpoch = 0
let snapshotAccessEpoch = 0
let snapshotPending = null
let snapshotController=null
let snapshotDisposed = false

function captureReaderSession() {
  if (typeof localStorage === 'undefined') return null;
  return JSON.stringify({...captureAuthSession(),actor:localStorage.getItem('userId'),permissions:readPermissionCache()});
}
let readerSession = captureReaderSession();
let readerSessionEpoch = 0;
function ownsReaderSession(session = readerSession, epoch = readerSessionEpoch) {
  return epoch === readerSessionEpoch && session === captureReaderSession();
}
function clearProtectedSnapshot(message) {
  snapshotAccessEpoch++
  snapshotRequestEpoch++
  snapshotPending = null
  snapshotController?.abort();snapshotController=null;raw.clear()
  snapshot.value = { signals: [], activeAlerts: [], todayTasks: [], recentEvents: [], careSuggestions: [], metrics: {} }
  lastSuccessAt.value = ''
  loading.value = false
  checking.value = false
  accessDenied.value = true
  loadError.value = message
}
function readerSessionChanged(event) {
  if (snapshotDisposed || (event?.key != null && !['token','userId','username','realName','permissionSession','userMenus','userRoleCodes'].includes(event.key))) return
  readerSessionEpoch++
  rawOpen.value=false;raw.clear()
  clearProtectedSnapshot('Your sign-in session changed. Sign in again and reselect the patient.')
}
function ensureReaderSession() {
  if (ownsReaderSession()) return true
  readerSessionChanged()
  return false
}

function validSourceInstant(value){
  if(typeof value!=='string')return false
  const m=value.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.\d{1,9})?Z$/)
  if(!m)return false
  const [year,month,day,hour,minute,second]=m.slice(1).map(Number),leap=year%4===0 && (year%100!==0 || year%400===0),days=[31,leap?29:28,31,30,31,30,31,31,30,31,30,31]
  return month>=1 && month<=12 && day>=1 && day<=days[month-1] && hour<24 && minute<60 && second<60
}
function alertSourceLines(item){
  const keys=['sourceStatus','sourceBindingStatus','currentSourceStatus','sourceQualificationSemantics','sourceQualificationAt']
  if(!item || typeof item!=='object' || Array.isArray(item))return ['Current source qualification unavailable']
  if(!keys.some(key=>Object.hasOwn(item,key)))return []
  if(!keys.every(key=>Object.hasOwn(item,key)))return ['Current source qualification unavailable']
  if(keys.every(key=>item[key]===null))return []
  const {sourceStatus:status,sourceBindingStatus:binding,currentSourceStatus:current,sourceQualificationSemantics:semantics,sourceQualificationAt:at}=item
  if(status==='SOURCE_UNAVAILABLE' && binding===null && current==='SOURCE_UNAVAILABLE' && semantics===null && at===null)return ['Current source qualification unavailable']
  const currentCopy={'CURRENT': 'Current source qualification: current', 'UNTRACKED': 'Current source: legacy handling', 'SOURCE_REVIEW_REQUIRED': 'Current source awaiting verification', 'SOURCE_CHANGED': 'Current source changed', 'SOURCE_INVALIDATED': 'Current source invalidated', 'SOURCE_UNAVAILABLE': 'Current source qualification unavailable'}, bindingCopy={'CURRENT_CONTENT': 'Historical link matches current content', 'UNBOUND': 'Historical link has no version binding', 'CONTENT_CHANGED': 'Historical link refers to an earlier source version', 'GENERATION_CHANGED': 'Historical link refers to an earlier source version', 'MISSING_ANCHOR': 'Historical source link could not be verified', 'SOURCE_MISSING': 'Historical source link could not be verified', 'STORE_CONFLICT': 'Historical source link could not be verified'}
  if(![status,binding,current].every(value=>typeof value==='string') || !Object.hasOwn(currentCopy,current) || !Object.hasOwn(bindingCopy,binding) || !['CURRENT','UNTRACKED','SOURCE_REVIEW_REQUIRED','SOURCE_CHANGED','SOURCE_INVALIDATED','SOURCE_UNAVAILABLE','UNKNOWN_NEEDS_RECHECK'].includes(status) || semantics!=='CURRENT_CHECK' || !validSourceInstant(at))return ['Current source qualification unavailable']
  if(current==='SOURCE_UNAVAILABLE' && !['MISSING_ANCHOR','SOURCE_MISSING'].includes(binding))return ['Current source qualification unavailable']
  const coherent=binding==='MISSING_ANCHOR' || binding==='SOURCE_MISSING' ? status==='SOURCE_UNAVAILABLE' && current==='SOURCE_UNAVAILABLE' : binding==='STORE_CONFLICT' ? status==='SOURCE_UNAVAILABLE' : binding==='UNBOUND' ? status===(current==='CURRENT'?'UNKNOWN_NEEDS_RECHECK':current) : binding==='GENERATION_CHANGED' ? status==='SOURCE_CHANGED' : binding==='CONTENT_CHANGED' ? status==='SOURCE_CHANGED' || status===current && !['CURRENT','UNTRACKED'].includes(current) : status===(['CURRENT','UNTRACKED'].includes(current)?'CURRENT':current)
  if(!coherent)return ['Current source qualification unavailable']
  return [bindingCopy[binding],currentCopy[current],...(status==='UNKNOWN_NEEDS_RECHECK'?['Historical link needs rechecking']:[]),'Current source checked at '+at]
}
// Completion ownership is independent of whether the list has loaded successfully.
function captureSnapshotOwner() {
  return { patientId: patientId.value, session: readerSession, sessionEpoch: readerSessionEpoch,
    accessEpoch: snapshotAccessEpoch, route: route.fullPath, available: !accessDenied.value }
}
function ownsSnapshotContext(owner) {
  return !snapshotDisposed && owner.patientId === patientId.value
    && owner.accessEpoch === snapshotAccessEpoch && owner.route === route.fullPath
    && ownsReaderSession(owner.session, owner.sessionEpoch)
}
function ownsSnapshotOwner(owner) {
  return owner.available && !accessDenied.value && ownsSnapshotContext(owner)
}
function bindSnapshotChanged() {
  const owner = captureSnapshotOwner()
  return () => { if (ownsSnapshotContext(owner)) return loadSnapshot() }
}

const metrics = computed(() => snapshot.value.metrics || {})
const activeAlerts = computed(() => snapshot.value.activeAlerts || [])
const todayTasks = computed(() => snapshot.value.todayTasks || [])
const recentEvents = computed(() => snapshot.value.recentEvents || [])
const primarySuggestion = computed(() => measurementNeedsReview.value ? ot('missingContext') : ot('unassessed'))
const statusTone = computed(() => ({ CRITICAL: 'critical', WARNING: 'warning', STABLE: 'empty', NO_DATA: 'empty' }[snapshot.value.overallStatus] || 'empty'))
const statusIcon = computed(() => ['CRITICAL','WARNING'].includes(snapshot.value.overallStatus)?WarningFilled:Clock)
const illustratedShortcuts = computed(() => {
  const { menuPaths = [], roleCodes = [] } = readPermissionCache() || {}
  return [
    { path: '/bp-self-monitor', label: 'Blood Pressure & Glucose', description: 'Daily measurements and records', image: healthJournalSmall },
    { path: '/medication', label: 'Medication Management', description: 'Medication, Reminder and Medication Log', image: medicationCareSmall },
    { path: '/dialysis', label: 'Dialysis Records', description: 'Structured entries and trend analysis', image: dialysisCareSmall },
    { path: '/medical-record', label: 'Medical Records', description: 'Reports and indicator trends', image: recordsCareSmall }
  ].filter(item => canAccessWorkspace(item.path, menuPaths, roleCodes))
    .map(item => ({ ...item, path: resolveWorkspaceEntry(item.path, menuPaths, roleCodes) }))
})

function completeSnapshot(data) {
  const sections = ['signals', 'activeAlerts', 'todayTasks', 'recentEvents']
  const counters = ['activeAlertCount', 'criticalAlertCount', 'todayTaskCount', 'completedTaskCount', 'adherenceRate', 'dataCompleteness']
  return sections.every(key => Array.isArray(data?.[key]) && data[key].every(row => row && typeof row === 'object' && !Array.isArray(row)))
    && counters.every(key => Number.isFinite(data.metrics?.[key]) && data.metrics[key] >= 0)
}

async function loadSnapshot(silent = false) {
  const requestedPatientId = patientId.value
  const requestedDays = days.value
  if (snapshotDisposed || !requestedPatientId || !ensureReaderSession()) return
  const session = readerSession, sessionEpoch = readerSessionEpoch,auth={...captureAuthSession(),actorId:localStorage.getItem('userId')},permissions=JSON.stringify(readPermissionCache())
  const requestEpoch = ++snapshotRequestEpoch
  const pending = { patientId: requestedPatientId, days: requestedDays }
  snapshotPending = pending
  snapshotController?.abort();const controller=new AbortController();snapshotController=controller;
  // 仅在同一患者、时间范围和账号下保留上次成功结果。切换上下文和拒权仍由原有守卫立即清空。
  loading.value = true
  try {
    const res = await monitoringSnapshotBounded({patientId:requestedPatientId,days:requestedDays},{expectedAuth:auth,signal:controller.signal})
    if (snapshotDisposed || requestEpoch !== snapshotRequestEpoch || requestedPatientId !== patientId.value || !ownsReaderSession(session, sessionEpoch) || requestedDays!==days.value || !isAuthSessionCurrent(auth) || permissions!==JSON.stringify(readPermissionCache())) return
    if (res.code === 200) {
      if(!boundedMeasurementContext(res.data,requestedPatientId,requestedDays) || !completeSnapshot(res.data))throw new Error(ot('unavailable'));
      snapshot.value = localizeSnapshot(res.data)
      loadError.value = ''
      lastSuccessAt.value = new Date().toISOString()
      accessDenied.value = false
    } else {
      throw Object.assign(new Error(res.msg || 'Monitoring data could not be loaded.'), { code: res.code })
    }
  } catch (error) {
    if (snapshotDisposed || requestEpoch !== snapshotRequestEpoch || requestedPatientId !== patientId.value || !ownsReaderSession(session, sessionEpoch) || requestedDays!==days.value || !isAuthSessionCurrent(auth) || permissions!==JSON.stringify(readPermissionCache())) return
    if ([401, 403].includes(Number(error.response?.status || error.status || error.code))) {
      clearProtectedSnapshot('Monitoring access is unavailable or has been revoked. Retry to recheck access.')
      return
    }
    loadError.value = error.message || 'Monitoring data could not be loaded.'
  } finally {
    if (snapshotPending === pending) snapshotPending = null
    if (!snapshotDisposed && requestEpoch === snapshotRequestEpoch) { loading.value = false;if(!ownsReaderSession(session,sessionEpoch)||!isAuthSessionCurrent(auth)||permissions!==JSON.stringify(readPermissionCache()))clearProtectedSnapshot(ot('denied')) }
  }
}

// Only automatic wakes share a pending read. Explicit and post-write refreshes
// must still dispatch so new patient/range choices and saved changes take priority.
function refreshSnapshotInBackground() {
  if (snapshotDisposed || accessDenied.value || document.hidden || !autoRefresh.value) return
  if (snapshotPending?.patientId === patientId.value && snapshotPending?.days === days.value) return
  return loadSnapshot(true)
}

function resetTimer() {
  if (timer) window.clearInterval(timer)
  timer = null
  if (patientId.value && autoRefresh.value && !snapshotDisposed) timer = window.setInterval(refreshSnapshotInBackground, 30000)
}

async function runCheck() {
  if (snapshotDisposed || !ensureReaderSession() || accessDenied.value || !patientId.value) return
  const owner = captureSnapshotOwner()
  checking.value = true
  try {
    await checkThresholds(patientId.value)
    if (!ownsSnapshotOwner(owner)) return
    await loadSnapshot(true)
    if (!ownsSnapshotOwner(owner)) return
    ElMessage.success('Alert checks completed')
  } catch (error) {
    if (!ownsSnapshotOwner(owner)) return
    throw error
  } finally {
    if (ownsSnapshotOwner(owner)) checking.value = false
  }
}

async function acknowledgeAlert(alert) {
  if (snapshotDisposed || !ensureReaderSession() || accessDenied.value || !patientId.value) return
  const owner = captureSnapshotOwner()
  try {
    await acknowledge(alert.id)
  } catch (error) {
    if (!ownsSnapshotOwner(owner)) return
    throw error
  }
  if (!ownsSnapshotOwner(owner)) return
  ElMessage.success('Alert confirmed')
  await loadSnapshot(true)
}

async function resolveAlert(alert) {
  if (snapshotDisposed || !ensureReaderSession() || accessDenied.value || !patientId.value || loading.value || loadError.value) return
  const owner = captureSnapshotOwner(), alertId = alert.id
  // 弹窗期间可能自动刷新。保存打开时的告警事实，来源核对时间会随读取更新，不单独作为变更依据。
  const fields = ['status', 'type', 'level', 'title', 'value', 'triggeredAt', 'handlingNote',
    'sourceStatus', 'sourceBindingStatus', 'currentSourceStatus', 'sourceQualificationSemantics']
  const previous = fields.map(field => alert[field])
  const matchesAlert = () => activeAlerts.value.some(item =>
    item.id === alertId && item.status !== 'RESOLVED' && fields.every((field, index) => item[field] === previous[index]))
  if (!matchesAlert()) return
  const result = await ElMessageBox.prompt('Describe the action taken, repeat measurement, or follow-up plan.', 'Resolve alert', {
    confirmButtonText: 'Mark as resolved', cancelButtonText: 'Cancel', inputType: 'textarea',
    inputPlaceholder: 'For example: rested for 10 minutes, then measured 138/86; continue monitoring.',
    inputValidator: value => value?.trim() ? true : 'Enter a resolution note'
  }).catch(() => null)
  if (!result || (result.action && result.action !== 'confirm') || !ownsSnapshotOwner(owner)) return
  if (loading.value || loadError.value || !matchesAlert()) {
    ElMessage.warning('The alert changed or the latest data is unavailable. Refresh and review the alert again. Your note was not submitted.')
    return
  }
  try {
    await resolve(alertId, result.value.trim())
  } catch (error) {
    if (!ownsSnapshotOwner(owner)) return
    throw error
  }
  if (!ownsSnapshotOwner(owner) || !matchesAlert()) return
  ElMessage.success('Alert resolved')
  await loadSnapshot(true)
}

async function completeMedication(task) {
  if (snapshotDisposed || !ensureReaderSession() || accessDenied.value || !patientId.value) return
  const owner = captureSnapshotOwner()
  try {
    await actionIntake(task.id, 'TAKEN', '')
  } catch (error) {
    if (!ownsSnapshotOwner(owner)) return
    throw error
  }
  if (!ownsSnapshotOwner(owner)) return
  ElMessage.success('Medication intake recorded')
  await loadSnapshot(true)
}

function signalTone(status) { return ({ CRITICAL: 'critical', WARNING: 'warning', DELAYED: 'delayed', NORMAL: 'normal', PENDING: 'pending' }[status] || 'empty') }
function alertLevel(level) { return ({ CRITICAL: 'Critical', WARNING: 'Warning', INFO: 'Notice' }[level] || 'Notice') }
function isTaskDone(task) { return !task.nextAction && (task.status === 'TAKEN' || task.status === 'COMPLETED') }
function taskStatusText(status) { return ({ PENDING: 'Pending', TAKEN: 'Taken', SNOOZED: 'Snoozed', SKIPPED: 'Skipped', MISSED: 'Missed', PLANNED: 'Planned', COMPLETED: 'Completed', CANCELLED: 'Cancelled' }[status] || status || 'Pending') }
function taskTagType(status) { return ({ TAKEN: 'success', COMPLETED: 'success', MISSED: 'danger', SKIPPED: 'info', SNOOZED: 'warning', CANCELLED: 'info' }[status] || 'warning') }
function taskTypeText(type) { if (type === 'MEDICATION_WORKFLOW') return medicationText('intakeTitle'); return type === 'DIALYSIS' ? 'Dialysis schedule' : 'Medication plan' }
function eventTypeText(type) { return ({ SYMPTOM: 'Symptom record', VISIT: 'Visit record', NOTE: 'Health note', MEDICATION: 'Medication', DIALYSIS: 'Dialysis', MEASUREMENT: 'Measurement', INTAKE: 'Medication check-in', MEDICATION_LOG: 'Medication record' }[type] || 'Health event') }
function timeOnly(value) { return value ? String(value).slice(11, 16) : '—' }
function shortDateTime(value) { return value ? String(value).slice(5, 16).replace('T', ' ') : '—' }
function formatDateTime(value) { return value ? String(value).replace('T', ' ').slice(0, 16) : 'None' }
function formatRelative(value) {
  if (!value) return 'No data'
  const time = new Date(String(value).replace(' ', 'T')).getTime()
  if (Number.isNaN(time)) return formatDateTime(value)
  const minutes = Math.max(0, Math.floor((Date.now() - time) / 60000))
  if (minutes < 1) return 'just now'
  if (minutes < 60) return `${minutes} minute${minutes === 1 ? '' : 's'} ago`
  if (minutes < 1440) { const hours = Math.floor(minutes / 60); return `${hours} hour${hours === 1 ? '' : 's'} ago` }
  const daysAgo = Math.floor(minutes / 1440)
  return `${daysAgo} day${daysAgo === 1 ? '' : 's'} ago`
}

function localizeSnapshot(data) {
  const hasWorkflowTasks = (data.todayTasks || []).some(item => item.nextAction)
  const statusLabels = { CRITICAL: 'Immediate attention required', WARNING: 'Items need attention', NO_DATA: 'Awaiting health data', STABLE: 'Health status is stable' }
  const signalLabels = { bloodPressure: 'Blood pressure', glucose: 'Blood glucose', dialysis: 'Dialysis monitoring', medication: "Today's medications" }
  const signalStatus = { CRITICAL: 'Critical', WARNING: 'Needs attention', DELAYED: 'Data overdue', PENDING: 'In progress', NO_DATA: 'No data', NORMAL: 'Normal' }
  const signals = (data.signals || []).map(signal => ({
    ...signal,
    label: signalLabels[signal.key] || signal.label,
    statusLabel: signalStatus[signal.status] || signal.statusLabel,
    freshnessText: hasWorkflowTasks && signal.key === 'medication' ? 'This legacy summary includes only independent legacy tasks; review collaborative facts and follow-up separately.' : signal.updatedAt ? formatRelative(signal.updatedAt) : (signal.key === 'medication' ? 'No medication tasks scheduled today' : 'Awaiting the first record')
  }))
  const suggestions = []
  if ((data.todayTasks || []).some(item => item.nextAction)) suggestions.push('Collaborative medication follow-up is excluded from this legacy completion rate. A recorded fact or ended follow-up does not establish safety.')
  if (data.overallStatus === 'CRITICAL') suggestions.push('A critical reading was detected. Repeat the measurement now and contact a clinician promptly if symptoms are present.')
  if (!signals.some(item => item.key === 'bloodPressure' && item.status !== 'NO_DATA')) suggestions.push('No recent blood-pressure record is available. Consider taking a resting measurement.')
  if (!signals.some(item => item.key === 'glucose' && item.status !== 'NO_DATA')) suggestions.push('No recent blood-glucose record is available. Add one if it is part of the care plan.')
  const pending = (data.todayTasks || []).filter(item => !item.nextAction && ['PENDING', 'MISSED', 'SNOOZED'].includes(item.status)).length
  if (pending) suggestions.push(`${pending} medication task${pending === 1 ? '' : 's'} still need attention today.`)
  if ((data.metrics?.dataCompleteness ?? 0) < 50) suggestions.push('Monitoring coverage is limited. Regular entries will make trend assessments more reliable.')
  if (!suggestions.length) suggestions.push('No urgent items are present. Continue recording measurements, medications, and follow-up visits as planned.')
  return { ...data, statusLabel: statusLabels[data.overallStatus] || data.statusLabel, signals, careSuggestions: suggestions }
}

watch(userMenus, readerSessionChanged, { deep: true, flush: 'sync' })
watch(() => route.fullPath, () => {
  clearProtectedSnapshot('')
  if (route.path === '/monitoring' && patientId.value && ownsReaderSession()) loadSnapshot()
}, { flush: 'sync' })
watch(days,()=>{clearProtectedSnapshot('');accessDenied.value=false},{flush:'sync'})
watch(patientId, () => {
  rawOpen.value=false;raw.clear();snapshotController?.abort();
  snapshotAccessEpoch++
  readerSession = captureReaderSession()
  readerSessionEpoch++
  snapshotRequestEpoch++
  snapshotPending = null
  loading.value = false
  checking.value = false
  snapshot.value = { signals: [], activeAlerts: [], todayTasks: [], recentEvents: [], careSuggestions: [], metrics: {} }
  loadError.value = ''
  lastSuccessAt.value = ''
  accessDenied.value = false
  loadSnapshot()
  resetTimer()
}, { immediate: true, flush: 'sync' })
onMounted(() => { resetTimer(); document.addEventListener('visibilitychange', handleVisibility); window.addEventListener('storage', readerSessionChanged); window.addEventListener('auth-session-cleared', readerSessionChanged);window.addEventListener('auth-session-changed',readerSessionChanged);window.addEventListener('permissions-changed',readerSessionChanged) })
onUnmounted(() => {
  snapshotDisposed = true
  snapshotRequestEpoch++
  snapshotPending = null
  if (timer) window.clearInterval(timer)
  document.removeEventListener('visibilitychange', handleVisibility)
  window.removeEventListener('storage', readerSessionChanged)
  window.removeEventListener('auth-session-cleared', readerSessionChanged);window.removeEventListener('auth-session-changed',readerSessionChanged);window.removeEventListener('permissions-changed',readerSessionChanged);snapshotController?.abort()
})
function handleVisibility() { return refreshSnapshotInBackground() }
</script>

<style scoped>
.monitoring-page .monitoring-controls{padding:0;align-items:center;gap:10px}
.monitoring-page .control-field{min-width:0;flex-direction:row;align-items:center;gap:8px}
.monitoring-page .control-field>span{font-size:14px;line-height:1.4}
.monitoring-page .status-side{min-width:0}
.monitoring-page .status-actions{flex-wrap:wrap}
.monitoring-page .status-actions .el-button{margin-inline:0;height:auto;white-space:normal;line-height:1.45}
@media(max-width:768px){
  .monitoring-page .monitoring-controls{grid-template-columns:minmax(0,1fr) auto}
  .monitoring-page .control-field:not(.control-field--switch){align-items:flex-start;flex-direction:column}
  .monitoring-page .control-field--switch{flex-direction:column;justify-content:flex-end}
  .monitoring-page .refresh-button{grid-column:1/-1}
}
.monitoring-page { min-width: 0; }
.monitoring-page .monitoring-controls .range-select { width: 136px; }
.monitoring-page .illustrated-shortcut strong { font-size: 15px; line-height: 1.5; }
.monitoring-page .monitor-metric small, .monitoring-page .status-meta small { font-size: 13px; line-height: 1.6; }
@media (max-width: 600px) { .monitoring-page .monitoring-controls { width: 100%; padding: 0; border: 0; background: transparent; box-shadow: none; gap: 12px; } .monitoring-page .monitoring-controls .range-select { width: 100%; min-width: 120px; } .monitoring-page .control-field { flex: 1; min-width: 100px; } .monitoring-page .refresh-button { flex: 1; margin: 0; } }

.alert-source-facts, .alert-source-note { color: var(--ink-700); font-size: 12px; line-height: 1.5; overflow-wrap: anywhere; }
.alert-source-facts { margin-top: 8px; }
.alert-source-facts p { margin: 3px 0; }
.workflow-task-link{display:inline-flex;align-items:center;min-height:44px;min-width:44px;padding:.5rem;overflow-wrap:anywhere}.workflow-task-link:focus-visible{outline:2px solid var(--el-color-primary);outline-offset:2px}.workflow-task-truth,.workflow-metric-limit{overflow-wrap:anywhere}

.read-state { padding: 14px 18px; margin-bottom: 16px; border: 1px solid var(--line-strong); border-radius: 12px; background: var(--surface-subtle); color: var(--ink-800); overflow-wrap: anywhere; }
.read-state--error { border-color: var(--danger); }
.alert-list-summary, .trend-view-controls { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; margin: 12px 0; }
.alert-list-summary { justify-content: space-between; }
.alert-list-summary a, .trend-view-controls button { min-height: 44px; display: inline-flex; align-items: center; padding: 8px 12px; color: var(--care-800); }
.trend-view-controls button { font: inherit; border: 1px solid var(--line-strong); border-radius: 8px; background: var(--paper); cursor: pointer; }
.trend-view-controls button[aria-pressed="true"] { background: var(--care-50); border-color: var(--care-700); }
.trend-view-controls button:focus-visible, .trend-data-wrap:focus-visible, .alert-list-summary a:focus-visible { outline: 3px solid var(--care-600); outline-offset: 3px; }
.trend-context { color: var(--ink-700); }
.trend-data-wrap { overflow-x: auto; }
.trend-data-wrap table { border-collapse: collapse; width: 100%; color: var(--ink-800); }
.trend-data-wrap th, .trend-data-wrap td { padding: 10px; border-bottom: 1px solid var(--line); text-align: start; }
.trend-data-wrap caption { text-align: start; padding: 8px 0; }

.monitoring-page {
  max-width: 1480px;
  margin: 0 auto;
  padding: 32px 34px 48px;
  color: var(--ink-950, #172421);
}

.monitoring-controls { box-sizing: border-box; display: flex; align-items: flex-end; flex-wrap: wrap; gap: 12px; max-width: 100%; }

.control-field {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.control-field > span { padding-left: 2px; color: var(--ink-500); font-size: 12px; font-weight: 500; }

.control-field--switch {
  min-width: 72px;
  align-items: center;
}

.range-select {
  width: 112px;
}

.refresh-button {
  min-width: 104px;
}

.status-hero {
  position: relative;
  min-height: 144px;
  padding: 28px 30px;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) minmax(240px, auto);
  align-items: center;
  gap: 22px;
  overflow: hidden;
  border: 1px solid var(--line-strong);
  border-radius: 16px;
  background: var(--surface-subtle);
  box-shadow: none;
}

.status-hero::before {
  content: "";
  position: absolute;
  inset: 22px auto 22px 0;
  width: 4px;
  border-radius: 0 6px 6px 0;
  background: var(--care-600, #31877a);
}

.status-orb {
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--care-700, #267266);
  border: 1px solid var(--care-100);
  border-radius: 22px;
  background: color-mix(in srgb, var(--paper) 70%, transparent);
  box-shadow: none;
}

.status-copy {
  min-width: 0;
}

.status-label {
  color: var(--care-700, #267266);
  font-size: 11px;
  font-weight: 750;
  letter-spacing: .1em;
}

.status-copy h2 {
  margin: 7px 0 8px;
  color: var(--ink-950, #172421);
  font-size: clamp(24px, 2.2vw, 31px);
  font-weight: 770;
  letter-spacing: -.035em;
}

.status-copy p {
  max-width: 680px;
  margin: 0;
  color: var(--ink-700, #405651);
  font-size: 14px;
  line-height: 1.65;
}

.status-side {
  min-width: 240px;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 14px;
}

.status-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  color: var(--ink-500, #70847f);
}

.status-meta > span {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--care-700, #267266);
  font-size: 12px;
  font-weight: 700;
}

.status-meta i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--care-600);
  box-shadow: 0 0 0 4px rgb(66 164 145 / 12%);
}

.status-meta small {
  font-size: 11px;
}

.status-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.status-hero--warning { border-color: var(--warning); background: var(--warning-soft); }

.status-hero--warning::before {
  background: var(--warning);
}

.status-hero--warning .status-orb {
  color: var(--warning);
  border-color: var(--warning-soft);
  background: var(--warning-soft);
}

.status-hero--critical { border-color: var(--danger); background: var(--danger-soft); }

.status-hero--critical::before {
  background: var(--danger);
}

.status-hero--critical .status-orb {
  color: var(--danger);
  border-color: var(--danger-soft);
  background: var(--danger-soft);
}

.status-hero--empty {
  border-style: dashed;
  box-shadow: none;
}

.illustrated-shortcuts {
  margin: 18px 0 14px;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.illustrated-shortcut {
  min-width: 0;
  min-height: 92px;
  padding: 12px 14px;
  display: flex;
  align-items: center;
  gap: 12px;
  color: var(--ink-950, #172421);
  text-decoration: none;
  border: 1px solid var(--line, #dde8e5);
  border-radius: 12px;
  background: var(--paper);
  transition: transform .18s ease, border-color .18s ease, box-shadow .18s ease;
}

.illustrated-shortcut:hover {
  transform: translateY(-2px);
  border-color: var(--line-strong);
  box-shadow: 0 10px 26px rgb(16 45 42 / 7%);
}

.illustrated-shortcut img { width: 64px; height: 54px; flex: 0 0 auto; object-fit: contain; }

.illustrated-shortcut span { min-width: 0; }
.illustrated-shortcut strong { display: block; font-size: 14px; }
.illustrated-shortcut small { display: block; margin-top: 6px; color: var(--ink-500); font-size: 13px; line-height: 1.6; }

.monitor-metrics,
.signal-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.monitor-metrics {
  margin: 18px 0 14px;
}

.monitor-metric {
  min-width: 0;
  min-height: 104px;
  padding: 17px 18px;
  display: flex;
  align-items: center;
  gap: 14px;
  border: 1px solid var(--line, #dde8e5);
  border-radius: 16px;
  background: var(--paper);
  box-shadow: 0 1px 2px rgb(16 45 42 / 3%);
}

.monitor-metric__icon {
  width: 42px;
  height: 42px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  color: var(--care-700, #267266);
  border-radius: 13px;
  background: var(--care-50, #eef8f5);
}

.monitor-metric__icon--alert {
  color: var(--warning);
  background: var(--warning-soft);
}

.monitor-metric > div {
  min-width: 0;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: baseline;
  column-gap: 8px;
}

.monitor-metric strong {
  color: var(--ink-950, #172421);
  font-size: 25px;
  line-height: 1.1;
  letter-spacing: -.03em;
}

.monitor-metric__time {
  max-width: 118px;
  overflow: hidden;
  font-size: 18px !important;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.monitor-metric span {
  color: var(--ink-700, #405651);
  font-size: 12px;
  font-weight: 650;
}

.monitor-metric small {
  grid-column: 1 / -1;
  margin-top: 6px;
  color: var(--ink-400, #8fa09c);
  font-size: 11px;
}

.signal-grid {
  margin-bottom: 20px;
}

.signal-card {
  position: relative;
  min-width: 0;
  padding: 18px 19px;
  overflow: hidden;
  border: 1px solid var(--line, #dde8e5);
  border-radius: 16px;
  background: var(--paper);
  box-shadow: 0 1px 2px rgb(16 45 42 / 3%);
}

.signal-card::before {
  content: "";
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  background: var(--info);
}

.signal-card header,
.signal-card footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.signal-card header > span {
  color: var(--ink-700, #405651);
  font-size: 13px;
  font-weight: 700;
}

.signal-card em {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--ink-500, #70847f);
  font-size: 11px;
  font-style: normal;
  font-weight: 650;
}

.signal-card em i {
  width: 7px;
  height: 7px;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--info);
}

.signal-value {
  margin: 17px 0 15px;
  overflow: hidden;
  color: var(--ink-950, #172421);
  font-size: 28px;
  font-weight: 760;
  letter-spacing: -.035em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.signal-value small {
  color: var(--ink-500, #70847f);
  font-size: 12px;
  font-weight: 550;
}

.signal-card footer {
  color: var(--ink-400, #8fa09c);
  font-size: 11px;
}

.signal-card--normal::before,
.signal-card--normal em i {
  background: var(--success);
}

.signal-card--warning::before,
.signal-card--delayed::before,
.signal-card--warning em i,
.signal-card--delayed em i {
  background: var(--warning);
}

.signal-card--critical::before,
.signal-card--critical em i {
  background: var(--danger);
}

.signal-card--pending::before,
.signal-card--pending em i {
  background: var(--info);
}

.monitoring-main-grid,
.monitoring-lower-grid {
  display: grid;
  gap: 20px;
  margin-bottom: 20px;
}

.monitoring-main-grid {
  align-items: start;
  grid-template-columns: minmax(0, 1.5fr) minmax(350px, .82fr);
}

.monitoring-lower-grid {
  grid-template-columns: minmax(0, 1.12fr) minmax(330px, .88fr);
}

.monitor-panel {
  min-width: 0;
  padding: 22px 23px;
  overflow: visible;
  border: 1px solid var(--line, #dde8e5);
  border-radius: 18px;
  background: var(--paper);
  box-shadow: 0 1px 2px rgb(16 45 42 / 3%), 0 9px 28px rgb(16 45 42 / 4%);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.panel-head--compact {
  align-items: center;
}

.panel-kicker {
  display: block;
  margin-bottom: 5px;
  color: var(--care-600, #31877a);
  font-size: 10px;
  font-weight: 750;
  letter-spacing: .11em;
}

.panel-head h2 {
  margin: 0;
  color: var(--ink-950, #172421);
  font-size: 18px;
  font-weight: 740;
}

.panel-head p {
  margin: 6px 0 0;
  color: var(--ink-400, #8fa09c);
  font-size: 12px;
}

.panel-count {
  padding: 5px 10px;
  color: var(--care-800, #1c5a52);
  border-radius: 999px;
  background: var(--care-50, #eef8f5);
  font-size: 11px;
  font-weight: 700;
}

.chart-legend {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 12px;
  color: var(--ink-500, #70847f);
  font-size: 11px;
}

.chart-legend span {
  display: flex;
  align-items: center;
  gap: 6px;
}

.chart-legend i {
  width: 16px;
  height: 3px;
  border-radius: 2px;
}

.legend-systolic { background: var(--chart-systolic); }
.legend-diastolic { background: var(--chart-diastolic); }
.legend-glucose { background: var(--chart-glucose); }

.monitor-chart {
  width: 100%;
  height: 350px;
  margin-top: 10px;
}

.alert-list {
  margin-top: 12px;
}

.alert-row {
  padding: 14px 0;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: start;
  gap: 8px 10px;
  border-bottom: 1px solid var(--line-soft, #edf2f1);
}

.alert-row:last-child {
  border-bottom: 0;
}

.alert-level {
  padding: 5px 8px;
  color: var(--ink-700, #405651);
  border-radius: 7px;
  background: var(--surface-subtle);
  font-size: 10px;
  font-weight: 750;
}

.alert-row--critical .alert-level {
  color: var(--danger);
  background: var(--danger-soft);
}

.alert-row--warning .alert-level {
  color: var(--warning);
  background: var(--warning-soft);
}

.alert-row__body {
  min-width: 0;
}

.alert-row__body strong {
  display: block;
  overflow: hidden;
  color: var(--ink-950, #172421);
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.alert-row__body p {
  margin: 5px 0;
  color: var(--ink-700, #405651);
  font-size: 12px;
  line-height: 1.5;
}

.alert-row__body small {
  color: var(--ink-400, #8fa09c);
  font-size: 10px;
}

.alert-actions {
  grid-column: 2;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.alert-actions :deep(.el-button) {
  min-width: 70px;
  margin-left: 0;
}

.safe-empty,
.simple-empty {
  min-height: 190px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--ink-500, #70847f);
  text-align: center;
}

.safe-empty .el-icon {
  margin-bottom: 11px;
  color: var(--success);
}

.safe-empty strong {
  margin-bottom: 7px;
  color: var(--ink-700, #405651);
  font-size: 14px;
}

.safe-empty span,
.simple-empty {
  font-size: 12px;
}

.task-list,
.event-list {
  margin-top: 12px;
}

.task-item {
  min-height: 70px;
  padding: 13px 0;
  display: grid;
  grid-template-columns: 46px 36px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  border-bottom: 1px solid var(--line-soft, #edf2f1);
}

/* 跟踪任务的名称与真实随访状态共用纵向文本流，链接另起一行，不能挤窄名称或覆盖状态。 */
.task-item.task-item--workflow { grid-template-columns: 46px 36px minmax(0, 1fr); align-items: start; }
.workflow-task-copy { min-width: 0; overflow-wrap: anywhere; }
.workflow-task-copy strong { display: block; }
.workflow-task-truth { display: block; margin-top: 6px; line-height: 1.5; }
.task-item--workflow .workflow-task-link { grid-column: 3 / -1; justify-self: start; max-width: 100%; white-space: normal; }

.task-item:last-child {
  border-bottom: 0;
}

.task-item--done {
  opacity: .62;
}

.task-time {
  color: var(--ink-700, #405651);
  font-size: 12px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.task-icon {
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--care-700, #267266);
  border-radius: 10px;
  background: var(--care-50, #eef8f5);
}

.task-item strong {
  color: var(--ink-950, #172421);
  font-size: 13px;
}

.task-item p {
  margin: 4px 0 0;
  color: var(--ink-400, #8fa09c);
  font-size: 11px;
}

.task-item :deep(.el-button) {
  margin-left: 0;
}

.event-item {
  position: relative;
  padding: 9px 0 14px;
  display: grid;
  grid-template-columns: 15px minmax(0, 1fr);
  gap: 10px;
}

.event-item::before {
  content: "";
  position: absolute;
  left: 5px;
  top: 20px;
  bottom: -3px;
  width: 1px;
  background: var(--line, #dde8e5);
}

.event-item:last-child::before {
  display: none;
}

.event-dot {
  z-index: 1;
  width: 10px;
  height: 10px;
  margin-top: 4px;
  border: 2px solid var(--paper);
  border-radius: 50%;
  background: var(--care-600);
  box-shadow: 0 0 0 2px var(--care-100);
}

.event-item strong {
  color: var(--ink-950, #172421);
  font-size: 12px;
}

.event-item p {
  margin: 4px 0;
  color: var(--ink-700, #405651);
  font-size: 11px;
  line-height: 1.55;
}

.event-item small {
  color: var(--ink-400, #8fa09c);
  font-size: 10px;
}

.care-guidance {
  padding: 20px 23px;
  border: 1px solid var(--line-strong);
  border-radius: 18px;
  background: linear-gradient(135deg, var(--care-50), var(--paper));
}

.care-guidance header {
  display: flex;
  align-items: center;
  gap: 11px;
  color: var(--care-700, #267266);
}

.care-guidance header > .el-icon {
  font-size: 24px;
}

.care-guidance header div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.care-guidance header strong {
  color: var(--care-900, #163f3a);
  font-size: 14px;
}

.care-guidance header span {
  color: var(--ink-500, #70847f);
  font-size: 11px;
}

.care-guidance ol {
  margin: 15px 0 0;
  padding-left: 22px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 28px;
  color: var(--ink-700, #405651);
  font-size: 13px;
  line-height: 1.65;
}

@media (max-width: 1220px) {

  .illustrated-shortcuts { grid-template-columns: repeat(2, minmax(0, 1fr)); }

  .monitor-metrics,
  .signal-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .monitoring-main-grid,
  .monitoring-lower-grid {
    grid-template-columns: 1fr;
  }

  .alert-panel {
    order: -1;
  }
}

@media (max-width: 900px) {

  .monitoring-controls {
    width: 100%;
  }

  .status-hero {
    grid-template-columns: auto minmax(0, 1fr);
  }

  .status-side {
    grid-column: 1 / -1;
    width: 100%;
    padding-top: 16px;
    flex-direction: row;
    align-items: flex-end;
    justify-content: space-between;
    border-top: 1px solid rgb(38 114 102 / 12%);
  }

  .status-meta {
    align-items: flex-start;
  }
}

@media (max-width: 768px) {
  .monitoring-page {
    padding: 19px 14px 28px;
  }

  .monitoring-controls {
    padding: 9px;
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    align-items: end;
  }

  .range-select {
    width: 100%;
  }

  .control-field--switch {
    min-width: 82px;
  }

  .refresh-button {
    grid-column: 1 / -1;
    width: 100%;
  }

  .status-hero {
    min-height: auto;
    padding: 21px 18px;
    gap: 16px;
    border-radius: 18px;
  }

  .status-orb {
    width: 54px;
    height: 54px;
    border-radius: 16px;
  }

  .status-copy h2 {
    font-size: 22px;
  }

  .status-side {
    flex-direction: column;
    align-items: stretch;
  }

  .status-actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .status-actions :deep(.el-button) {
    width: 100%;
    margin-left: 0;
  }

  .monitor-metrics,
  .signal-grid {
    gap: 10px;
  }

  .monitor-metric {
    min-height: 92px;
    padding: 14px;
  }

  .signal-card {
    padding: 16px;
  }

  .monitor-panel {
    padding: 18px 16px;
    border-radius: 16px;
  }

  .panel-head {
    flex-direction: column;
  }

  .panel-head--compact {
    flex-direction: row;
    align-items: center;
  }

  .chart-legend {
    justify-content: flex-start;
  }

  .monitor-chart {
    height: 290px;
  }

  .task-item {
    grid-template-columns: 40px 34px minmax(0, 1fr) auto;
  }

  .task-item > :deep(.el-button) {
    grid-column: 3 / -1;
    width: 100%;
  }

  .care-guidance ol {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 480px) {
  .illustrated-shortcuts { grid-template-columns: 1fr; }

  .monitor-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .signal-grid {
    grid-template-columns: 1fr;
  }

  .monitor-metric {
    min-height: 82px;
  }

  .status-hero {
    grid-template-columns: 1fr;
  }

  .status-orb {
    width: 48px;
    height: 48px;
  }

  .status-actions {
    grid-template-columns: 1fr;
  }

  .alert-row {
    grid-template-columns: auto minmax(0, 1fr);
  }

  .alert-actions {
    grid-column: 1 / -1;
    justify-content: stretch;
  }

  .alert-actions :deep(.el-button) {
    flex: 1;
  }

  .task-item {
    grid-template-columns: 38px 32px minmax(0, 1fr);
  }

  .task-item > :deep(.el-tag),
  .task-item > :deep(.el-button) {
    grid-column: 3;
    justify-self: stretch;
  }
}
.monitoring-primary-column { display: flex; flex-direction: column; gap: 20px; min-width: 0; }
.monitoring-section-nav { display: flex; flex-wrap: wrap; gap: 8px; margin: 0 0 16px; }
.monitoring-section-nav a { display: inline-flex; align-items: center; justify-content: center; min-height: 44px; padding: 8px 16px; border: 1px solid var(--line-strong); border-radius: 9px; color: var(--care-800); background: var(--paper); text-decoration: none; font-weight: 650; }
.monitor-section-heading { scroll-margin-top: 88px; }
.monitor-section-heading:focus { outline: 3px solid var(--care-600); outline-offset: 5px; border-radius: 3px; }
.monitoring-section-nav a:focus-visible { outline: 3px solid var(--care-600); outline-offset: 3px; }
.monitoring-reference-legend { margin: 8px 0; color: var(--ink-700); font-size: 12px; line-height: 1.5; }
.monitoring-reference-legend span { display: inline-flex; align-items: baseline; gap: 7px; overflow-wrap: anywhere; }
.monitoring-reference-legend i { flex: 0 0 18px; border-top: 2px dashed var(--warning); }
@media (max-width: 768px) {
  .monitoring-page .monitor-metric { min-height: 96px; padding: 10px; gap: 8px; align-items: flex-start; }
  .monitoring-page .monitor-metric__icon { width: 24px; height: 24px; border-radius: 7px; }
  .monitoring-page .monitor-metric > div { grid-template-columns: minmax(0, 1fr); row-gap: 3px; }
  .monitoring-page .monitor-metric strong { font-size: 20px; line-height: 1.1; }
  .monitoring-page .monitor-metric span { line-height: 1.25; overflow-wrap: anywhere; }
  .monitoring-page .monitor-metric small { margin-top: 0; font-size: 13px; line-height: 1.5; overflow-wrap: anywhere; }
  .monitoring-page .monitor-metric__time { max-width: none; overflow: visible; white-space: normal; text-overflow: clip; font-size: 17px !important; overflow-wrap: anywhere; }
  .monitoring-section-nav a { flex: 1; padding-inline: 8px; }
}

</style>

<style scoped>
.monitoring-controls {
  --control-row-size: 44px;
}
body.care-senior .monitoring-controls {
  --control-row-size: 48px;
}
.monitoring-controls .range-select {
  --el-component-size: var(--control-row-size);
}
.monitoring-controls .range-select :deep(.el-select__wrapper),
.monitoring-controls .refresh-button {
  box-sizing: border-box;
  min-height: var(--control-row-size);
}
.monitoring-controls .refresh-button {
  height: auto;
}
</style>
