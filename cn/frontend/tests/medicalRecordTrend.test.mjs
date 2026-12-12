import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { parse, compileScript } from '@vue/compiler-sfc'
import { computed, effectScope, nextTick, reactive, ref, watch } from 'vue'

const source = readFileSync(new URL('../src/views/MedicalRecordManager.vue', import.meta.url), 'utf8')
function section(start, end) {
  const from = source.indexOf(start), to = source.indexOf(end, from)
  assert.ok(from >= 0 && to > from, start)
  return source.slice(from, to)
}

test('trend query is scoped to the selected patient and requires a test item', async t => {
  const { descriptor, errors } = parse(source)
  assert.deepEqual(errors, [])
  compileScript(descriptor, { id: 'medical-trend', inlineTemplate: true })
  const currentPatientId = ref(null), requests = [], queries = []
  const deps = {
    ref, computed, reactive, watch, currentPatientId, activeMenu: ref('trend'),
    route: reactive({ fullPath: '/medical-record?tab=trend' }), focusedMode: ref(false),
    uploadDialogVisible: ref(false), resetUploadState: () => {}, loadPatientList: () => {},
    captureMedicalReadOwner: () => ({ auth: { token: true } }), ownsMedicalRead: () => true,
    knownPatientName: id => 'Patient ' + id,
    api: {
      getAllItemNames: id => new Promise(resolve => requests.push({id, resolve})),
      getItemTrend: async (id, name, item) => { queries.push({id, name, item}); return {code: 200, data: []} }
    }
  }
  const body = [
    'let trendRequest=0, itemNamesRequest=0, trendController=null, itemNamesController=null, medicalReadDisposed=false;',
    section('const trendForm = reactive(', 'const recordStatus ='),
    section('function invalidateTrend()', 'function invalidatePatientNames()'),
    section('watch(() => [trendForm.patientId', 'watch(() => [filterForm.patientId'),
    section('function failTrend(', 'async function loadPatientList()'),
    section('watch(currentPatientId, (newVal, oldVal)', '</script>'),
    'return {trendForm, displayedPatientId, canQueryTrend, trendHint, trendStatus, allItemNames, loadTrend};'
  ].join('\n')
  const scope = effectScope()
  t.after(() => scope.stop())
  const view = scope.run(() => new Function(...Object.keys(deps), body)(...Object.values(deps)))
  const noPatient = view.trendHint.value
  assert.equal(requests.length, 0)
  currentPatientId.value = 4
  await nextTick()
  assert.equal(view.trendForm.patientId, 4)
  assert.notEqual(view.trendHint.value, noPatient)
  assert.equal(view.canQueryTrend.value, false)
  await view.loadTrend()
  assert.equal(queries.length, 0)
  view.trendForm.patientId = 8
  await nextTick()
  assert.equal(view.displayedPatientId.value, 8)
  assert.deepEqual(requests.map(r => r.id), [4, 8])
  requests[1].resolve({code: 200, data:['New item']})
  requests[0].resolve({code: 200, data:['Obsolete item']})
  await nextTick()
  assert.ok(view.allItemNames.value.includes('New item'))
  assert.ok(!view.allItemNames.value.includes('Obsolete item'))
  view.trendForm.itemName = '  New item  '
  assert.equal(view.canQueryTrend.value, true)
  await view.loadTrend()
  assert.deepEqual(queries, [{id:8, name:'Patient 8', item:'New item'}])
  assert.equal(view.trendStatus.value, 'empty')
  currentPatientId.value = 10
  await nextTick()
  assert.equal(view.trendForm.patientId, 10)
  assert.equal(view.trendForm.itemName, '')
  assert.equal(view.trendStatus.value, 'idle')
  assert.equal(requests[2].id, 10)
  view.trendForm.patientId = null
  await nextTick()
  assert.equal(view.trendHint.value, noPatient)
  assert.equal(requests.length, 3)
})

test('record and abnormal searches ignore repeat clicks but allow filter changes and post-save refresh', async t => {
  assert.match(source, /:loading="loading" @click="queryRecords"/)
  const requests = [], scope = effectScope()
  t.after(() => scope.stop())
  const deps = {
    watch, focusedMode: ref(false), medicalReadDisposed: false, loading: ref(false),
    records: ref([]), recordStatus: ref('idle'), permissionMenus: ref([]),
    filterForm: reactive({ patientId: 6, recordType: '', itemName: '' }),
    retireReviewWorkflow: () => {}, clearMedicalDetail: () => {},
    captureMedicalReadOwner: () => ({ auth: { token: true } }), ownsMedicalRead: () => true,
    validMedicalRecordBody: () => true,
    api: { listRecords: (params, options) => new Promise(resolve => requests.push({ params, options, resolve })) }
  }
  const body = [
    'let workflowListOwner, listController, recordListRequest = 0;',
    section('function invalidateRecords()', 'function invalidateTrend()'),
    section('watch(() => [filterForm.patientId', 'const recordTypeMap ='),
    section('function queryRecords()', 'function failTrend('),
    'return { queryRecords, loadRecords };'
  ].join('\n')
  const view = scope.run(() => new Function(...Object.keys(deps), body)(...Object.values(deps)))
  const first = view.queryRecords()
  view.queryRecords()
  assert.equal(requests.length, 1)
  assert.equal(requests[0].options.signal.aborted, false)
  deps.filterForm.recordType = 'BLOOD'
  assert.equal(requests[0].options.signal.aborted, true)
  const filtered = view.queryRecords()
  view.queryRecords()
  assert.equal(requests.length, 2)
  assert.equal(requests[1].params.recordType, 'BLOOD')
  const refreshed = view.loadRecords()
  assert.equal(requests.length, 3)
  assert.equal(requests[1].options.signal.aborted, true)
  requests[2].resolve({ code: 200, data: [{ id: 42 }] })
  requests[0].resolve({ code: 200, data: [{ id: 23 }] })
  requests[1].resolve({ code: 200, data: [] })
  await Promise.all([first, filtered, refreshed])
  assert.equal(deps.loading.value, false)
  assert.equal(deps.recordStatus.value, 'loaded')
  assert.deepEqual(deps.records.value, [{ id: 42 }])
})
