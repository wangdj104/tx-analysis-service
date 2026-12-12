import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import * as Vue from 'vue'
import { parse, compileScript } from '@vue/compiler-sfc'
import { transformSync } from 'esbuild'

const read = path => readFileSync(new URL('../src/' + path, import.meta.url), 'utf8')
const storage = (host, key) => host.dispatchEvent(Object.assign(new Event('storage'), { key }))
const preferences = ['chengxin-health-appearance-v1', 'care-senior', 'care-mode', 'table-columns']
const protectedKeys = [null, 'token', 'userId', 'username', 'realName', 'permissionSession', 'userMenus', 'userRoleCodes', 'currentPatientId']

function load(path, overrides = {}, host) {
  let source = read(path)
  if (path.endsWith('.vue')) source = compileScript(parse(source).descriptor, { id: 'storage' }).content
  const code = transformSync(source, { loader: 'js', format: 'cjs' }).code
  const module = { exports: {} }
  new Function('require', 'module', 'exports', 'window', code)(name => {
    if (name in overrides) return overrides[name]
    if (name === 'vue') return Vue
    if (name.startsWith('@/api/') || name.endsWith('.vue')) return {}
    if (name === '@/utils/commonCareGoal') return { goalId: Number }
    if (name === '@/utils/familyHandover') return {}
    if (name.startsWith('@/utils/')) return load(name.slice(2) + '.js')
    throw Error(name)
  }, module, module.exports, host)
  return module.exports
}

const names = [
  'useVisitFollowUp', 'useVisitDisposition', 'useMedicationExecution',
  'useCommonCareGoal', 'useStockWorkflow', 'useFamilyAssistance', 'useEmergencyAssistance'
]
const auth = { captureAuth: () => ({ actorId: '1' }), isAuthCurrent: () => true, newKey: () => 'example' }
for (const name of names) {
  test(name + ' keeps drafts on preferences and retires them on identity, permission and patient changes', t => {
    const host = new EventTarget(), patient = Vue.ref(1)
    const flow = load('composables/' + name + '.js')[name](patient, { ...auth, events: host })
    t.after(() => flow.dispose())
    const field = name === 'useCommonCareGoal' ? 'dialog' : 'draft'
    const edit = () => { flow.state[field] = { text: 'unfinished' } }
    edit()
    for (const key of preferences) {
      storage(host, key)
      assert.equal(flow.state[field]?.text, 'unfinished', key)
    }
    for (const key of protectedKeys) {
      edit()
      storage(host, key)
      assert.equal(flow.state[field], null, String(key))
    }
    for (const event of ['auth-session-cleared', 'auth-session-changed']) {
      edit()
      host.dispatchEvent(new Event(event))
      assert.equal(flow.state[field], null)
    }
    edit()
    patient.value = 2
    assert.equal(flow.state[field], null)
  })
}

test('an uncertain command survives preference changes with its exact original request', async t => {
  const host = new EventTarget()
  const session = load('utils/householdCommandSession.js').createHouseholdCommandSession({ ...auth, events: host, patient: 1 })
  t.after(() => session.dispose())
  const value = session.begin('EDIT', 4, { patientId: 1, expectedVersion: 2 }, { text: 'example' })
  const result = await session.submit(async () => { throw Error('offline') })
  assert.equal(result.phase, 'unknown')
  for (const key of preferences) storage(host, key)
  const retry = await session.retryIdentical(async sent => { assert.equal(sent, value); return 'saved' })
  assert.equal(retry.phase, 'succeeded')
  const owner = session.capture('detail')
  storage(host, 'permissionSession')
  assert.equal(session.owns(owner), false)
})

test('an open appointment stays selected across a theme change but closes on a session change', async t => {
  const host = new EventTarget()
  const component = load('components/visit-follow-up/AppointmentSchedulePreview.vue', {
    vue: { ...Vue, onUnmounted: callback => t.after(callback) },
    '@/composables/useVisitFollowUp': { useVisitFollowUp: () => ({ loadPreview() {} }) },
    '@/utils/visitFollowUpCopy': {}
  }, host).default
  const state = component.setup({ patientId: 1, inline: true }, { expose() {}, emit() {} })
  await state.open({ patientId: 1, sourceId: 3, sourceKind: 'CARE_APPOINTMENT' })
  storage(host, preferences[0])
  assert.equal(state.selected.value?.sourceId, 3)
  storage(host, 'userId')
  assert.equal(state.selected.value, null)
})
