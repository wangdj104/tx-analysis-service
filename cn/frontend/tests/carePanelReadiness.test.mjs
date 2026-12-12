// 使用真实组合式函数和内存中的接口响应，覆盖无权限、只读历史和失败重试。
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import * as Vue from 'vue'
import { transformSync } from 'esbuild'
import { parse, compileScript, compileStyle } from '@vue/compiler-sfc'

const read = path => readFileSync(new URL('../src/' + path, import.meta.url), 'utf8')

function load(path) {
  const module = { exports: {} }
  const code = transformSync(read(path), { loader: 'js', format: 'cjs' }).code
  new Function('require', 'module', 'exports', code)(id => {
    if (id === 'vue') return Vue
    if (id === '@/utils/householdCommandSession') return load('utils/householdCommandSession.js')
    if (id.startsWith('@/api/') || id === '@/utils/authSession') return {}
    throw Error(id)
  }, module, module.exports)
  return module.exports
}

function setup(t, name, api) {
  const flow = load('composables/' + name + '.js')[name](Vue.ref(7), {
    api, events: new EventTarget(), captureAuth: () => ({ actorId: 1 }), isAuthCurrent: () => true
  })
  t.after(() => flow.dispose())
  return flow
}

test('appointment preview honors current read capability independently of the write switch', async t => {
  let allowed = false, requests = 0
  const flow = setup(t, 'useVisitFollowUp', {
    capabilities: async () => ({ appointments: allowed, enabled: false }),
    nextAppointments: async () => {
      requests++
      return { patientId: 7, lanes: ['CARE_ITEM_APPOINTMENT', 'CARE_APPOINTMENT'].map(sourceKind => ({ sourceKind, status: 'EMPTY', item: null })) }
    }
  })
  await flow.loadPreview()
  assert.equal(requests, 0)
  assert.equal(flow.state.previewPhase, 'unavailableForPatient')
  allowed = true
  await flow.loadPreview()
  assert.equal(requests, 1)
  assert.equal(flow.state.previewPhase, 'ready')
  allowed = false
  await flow.loadPreview()
  assert.equal(flow.state.preview, null)
  assert.equal(requests, 1)
})

test('failed appointment access check never reuses stale permissions', async t => {
  let fail = false, requests = 0
  const flow = setup(t, 'useVisitFollowUp', {
    capabilities: async () => {
      if (fail) throw { status: 503, data: { errorCode: 'VISIT_FOLLOWUP_SCHEMA_NOT_READY' } }
      return { appointments: true }
    },
    nextAppointments: async () => { requests++; throw { status: 503 } }
  })
  await flow.loadPreview()
  assert.equal(flow.state.previewPhase, 'unavailable')
  fail = true
  await flow.loadPreview()
  assert.equal(requests, 1)
  assert.equal(flow.state.capabilities, null)
  assert.equal(flow.state.error, 'VISIT_FOLLOWUP_SCHEMA_NOT_READY')
})

test('medication list recovers after retry and stops exposing rows when access changes', async t => {
  let fail = true, allowed = true
  const flow = setup(t, 'useMedicationExecution', {
    capabilities: async () => ({ read: allowed }),
    list: async () => {
      if (fail) throw { status: 503 }
      return { items: [{ executionId: 15 }], nextCursor: 'next' }
    }
  })
  assert.equal((await flow.load()).phase, 'unavailable')
  assert.equal(flow.state.error, 'REQUEST_FAILED')
  fail = false
  assert.equal((await flow.load()).phase, 'succeeded')
  assert.equal(flow.state.error, null)
  assert.equal(flow.state.items.length, 1)
  allowed = false
  await flow.load()
  assert.equal(flow.state.items.length, 0)
  assert.equal(flow.state.nextCursor, null)
})

test('care panels compile with their scoped styles', () => {
  for (const file of ['alert-workflow/FollowUpList', 'family-assistance/AssistancePanel', 'stock-workflow/StockWorkPanel',
    'medication-execution/ReconciliationPanel', 'visit-follow-up/AppointmentFollowUpPanel',
    'visit-follow-up/AppointmentSchedulePreview', 'visit-follow-up/VisitDispositionPanel']) {
    const filename = 'components/' + file + '.vue'
    const { descriptor, errors } = parse(read(filename), { filename })
    assert.deepEqual(errors, [])
    compileScript(descriptor, { id: 'care-readiness', inlineTemplate: true })
    for (const style of descriptor.styles) {
      const result = compileStyle({ source: style.content, filename, id: 'data-v-care-readiness', scoped: style.scoped })
      assert.deepEqual(result.errors, [])
    }
  }
})

test('用药页只加载当前栏目所需的数据，执行详情单独读取', () => {
  const src = read('views/MedicationManager.vue')
  const block = src.slice(src.indexOf('function loadMedicationTab()'), src.indexOf('function getDosageFormName'))
  const calls = []
  const activeMenu = Vue.ref('drugs'), medicationDeepLink = Vue.ref(false)
  const load = new Function('activeMenu', 'medicationDeepLink', 'loadDrugs', 'loadPatientList', 'loadLogs',
    block + ';return loadMedicationTab')(activeMenu, medicationDeepLink,
    () => calls.push('drugs'), () => calls.push('patients'), () => calls.push('logs'))
  for (const [tab, expected] of Object.entries({ drugs: ['drugs'], category: ['drugs'], remind: ['drugs'], upload: ['patients'], logs: ['patients', 'logs'] })) {
    activeMenu.value = tab
    load()
    assert.deepEqual(calls.splice(0), expected)
  }
  medicationDeepLink.value = true
  load()
  assert.deepEqual(calls, [])
})

test('提醒列表仅在显示时读取，切换患者丢弃旧数据，读取失败可重试', async t => {
  const { descriptor } = parse(read('components/MedicationReminderPanel.vue'))
  const src = compileScript(descriptor, { id: 'reminders' }).content
  const module = { exports: {} }
  const requests = []
  const listReminders = id => new Promise((resolve, reject) => requests.push({ id, resolve, reject }))
  new Function('require', 'module', 'exports', transformSync(src, { format: 'cjs' }).code)(id => {
    if (id === 'vue') return { ...Vue, onUnmounted: () => {} }
    if (id === '@/api/medicationReminder') return { listReminders }
    return {}
  }, module, module.exports)
  const scope = Vue.effectScope()
  t.after(() => scope.stop())
  const props = Vue.reactive({ patientId: 1, active: false, medications: [] })
  const model = scope.run(() => module.exports.default.setup(props, { expose() {} }))
  assert.equal(requests.length, 0)
  props.active = true
  await Vue.nextTick()
  props.patientId = 2
  await Vue.nextTick()
  assert.deepEqual(requests.map(r => r.id), [1, 2])
  requests[0].resolve({data: [{ id: 25 }]})
  requests[1].reject(new Error('offline'))
  await Vue.nextTick()
  assert.equal(model.loadError.value, true)
  assert.deepEqual(model.rows.value, [])
  const retry = model.load()
  requests[2].resolve({data: [{id: 48}]})
  await retry
  assert.equal(model.loadError.value, false)
  assert.equal(model.rows.value[0].id, 48)
  props.active = false
  await Vue.nextTick()
  assert.equal(requests.length, 3)
  assert.deepEqual(model.rows.value, [])
})
