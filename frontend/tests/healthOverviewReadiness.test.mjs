import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { parse, compileScript, compileStyle } from '@vue/compiler-sfc'
import { ref } from 'vue'

const page = name => readFileSync(new URL('../src/views/' + name + '.vue', import.meta.url), 'utf8')
const monitoring = page('MonitoringCenter')
const clinical = page('ClinicalWorkbench')

test('health overview and clinical workbench templates and styles compile', () => {
  for (const source of [monitoring, clinical]) {
    const { descriptor, errors } = parse(source)
    assert.deepEqual(errors, [])
    compileScript(descriptor, { id: 'health-overview', inlineTemplate: true })
    for (const style of descriptor.styles) {
      assert.deepEqual(compileStyle({ source: style.content, filename: descriptor.filename,
        id: 'data-v-health-overview', scoped: style.scoped }).errors, [])
    }
  }
})

test('clinical overview reuses its 90-day data and reports access loss separately', async () => {
  const days = ref(90), extra = []
  const quality = rangeDays => ({ rangeDays, sessions: [], flags: [] })
  const dependencies = {
    ref, inject: (_, fallback) => fallback, draftTarget: ref(null), medicalReviewTarget: ref(null),
    medicalReviewClosed: ref(null), medicalReviewCompleted: ref(null), medicalReviewEpoch: ref(0),
    captureAuthSession: () => ({}), isAuthSessionCurrent: () => true, localStorage: { getItem: () => '1' },
    route: { fullPath: '/clinical-workbench' }, loading: ref(false), readPermissionCache: () => ({}),
    patientId: ref(4), dialysisDays: days, overview: ref({}), hydrateSchedule: () => {},
    getClinicalWorkbenchOverview: async () => ({ code: 200, data: {
      attention: { items: [] }, dataQuality: { issues: [] }, medicationSafety: { findings: [], medications: [] },
      emergencyCard: { medications: [], unresolvedAlerts: [] }, dialysisQuality: quality(90)
    } }),
    getDialysisQuality: async (_, range) => {
      extra.push(range)
      if (range === 180) throw { response: { status: 403 } }
      return { code: 200, data: quality(range) }
    }
  }
  const code = clinical.slice(clinical.indexOf('const overviewState ='), clinical.indexOf('function countValue('))
  const { load, overviewState } = new Function(...Object.keys(dependencies),
    'let loadEpoch = 0;\n' + code + '\nreturn { load, overviewState }')(...Object.values(dependencies))
  await load()
  assert.equal(overviewState.value, 'ready')
  assert.deepEqual(extra, [])
  days.value = 30
  await load()
  assert.deepEqual(extra, [30])
  assert.equal(dependencies.overview.value.dialysisQuality.rangeDays, 30)
  days.value = 180
  await load()
  assert.equal(overviewState.value, 'denied')
  assert.deepEqual(dependencies.overview.value, {})
})

test('monitoring keeps the same snapshot during refresh, rejects incomplete results and clears denied data', async () => {
  const prior = { patient: { id: 8 } }, snapshot = ref(prior), lastSuccessAt = ref('earlier'), loadError = ref('')
  let finish
  const deps = {
    snapshot, lastSuccessAt, loadError, loading: ref(false), accessDenied: ref(false),
    patientId: ref(8), days: ref(7), readerSession: 'current', readerSessionEpoch: 1,
    captureAuthSession: () => ({}), localStorage: { getItem: () => '1' }, readPermissionCache: () => ({}),
    ensureReaderSession: () => true, ownsReaderSession: () => true, isAuthSessionCurrent: () => true,
    monitoringSnapshotBounded: () => new Promise(resolve => { finish = resolve }),
    boundedMeasurementContext: () => true, localizeSnapshot: x => x, ot: key => key,
    clearProtectedSnapshot: () => { snapshot.value = {}; lastSuccessAt.value = '' }
  }
  const code = monitoring.slice(monitoring.indexOf('function completeSnapshot('), monitoring.indexOf('function refreshSnapshotInBackground('))
  const load = new Function(...Object.keys(deps),
    'let snapshotDisposed=false,snapshotRequestEpoch=0,snapshotPending=null,snapshotController=null;\n' + code + '\nreturn loadSnapshot')(...Object.values(deps))
  const first = load(true)
  assert.equal(lastSuccessAt.value, 'earlier')
  assert.deepEqual(snapshot.value, prior)
  finish({ code: 200, data: { activeAlerts: [] } })
  await first
  assert.equal(loadError.value, 'unavailable')
  assert.deepEqual(snapshot.value, prior)
  const second = load()
  finish({ code: 403 })
  await second
  assert.equal(lastSuccessAt.value, '')
  assert.deepEqual(snapshot.value, {})
})

function resolutionFixture() {
  const sent = [], successes = [], warnings = []
  const activeAlerts = ref([{ id: 9, status: 'PENDING', level: 'WARNING', value: 'a', currentSourceStatus: 'CURRENT' }])
  let accept, cancel
  const deps = {
    snapshotDisposed: false, ensureReaderSession: () => true, patientId: ref(7), accessDenied: ref(false),
    captureSnapshotOwner: () => ({}), ownsSnapshotOwner: () => true,
    activeAlerts, loading: ref(false), loadError: ref(''),
    ElMessageBox: { prompt: () => new Promise((ok, reject) => { accept = ok; cancel = reject }) },
    ElMessage: { success: text => successes.push(text), warning: text => warnings.push(text) },
    resolve: async (...args) => { sent.push(args) }, loadSnapshot: async () => {}
  }
  const code = monitoring.slice(monitoring.indexOf('async function resolveAlert('), monitoring.indexOf('async function completeMedication('))
  const resolveAlert = new Function(...Object.keys(deps), code + '\nreturn resolveAlert')(...Object.values(deps))
  const pending = resolveAlert(activeAlerts.value[0])
  return { ...deps, sent, successes, warnings, pending, cancel, confirm: () => accept({ action: 'confirm', value: ' note ' }) }
}

test('resolution rechecks refresh state and the exact alert facts before sending', async () => {
  for (const change of [
    f => { f.loading.value = true },
    f => { f.loadError.value = 'unavailable' },
    f => { f.activeAlerts.value = [] },
    f => { f.activeAlerts.value[0].status = 'ACKNOWLEDGED' },
    f => { f.activeAlerts.value[0].level = 'CRITICAL' },
    f => { f.activeAlerts.value[0].value = 'b' },
    f => { f.activeAlerts.value[0].currentSourceStatus = 'SOURCE_CHANGED' }
  ]) {
    const f = resolutionFixture()
    change(f)
    f.confirm()
    await f.pending
    assert.equal(f.sent.length, 0)
    assert.equal(f.successes.length, 0)
    assert.equal(f.warnings.length, 1)
  }
})

test('closing the prompt never resolves the alert and unchanged refreshes allow confirmation', async () => {
  for (const action of ['cancel', 'close']) {
    const f = resolutionFixture()
    f.cancel(action)
    await f.pending
    assert.equal(f.sent.length + f.successes.length + f.warnings.length, 0)
  }
  const f = resolutionFixture()
  f.activeAlerts.value = [{ ...f.activeAlerts.value[0], sourceQualificationAt: '2026-12-12T02:00:00Z' }]
  f.confirm()
  await f.pending
  assert.deepEqual(f.sent, [[9, 'note']])
  assert.equal(f.successes.length, 1)
})
