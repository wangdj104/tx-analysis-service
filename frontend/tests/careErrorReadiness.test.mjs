// Component state, error presentation, and request-boundary contracts; no live APIs.
import assert from 'node:assert/strict'
import test from 'node:test'
import {readFileSync} from 'node:fs'
import { createRequire } from 'node:module'
import path from 'node:path'
import { parse, compileScript } from '@vue/compiler-sfc'
import { transformSync } from 'esbuild'
import * as Vue from 'vue'
import { renderToString } from '@vue/server-renderer'
import axios from 'axios'
const {reactive,ref,watch,effectScope}=Vue
const source=readFileSync(new URL('../src/components/CareEntryDialog.vue',import.meta.url),'utf8')
test('live required-field errors persist until the corresponding input is corrected',t=>{
 const scope=effectScope(),form=reactive({kind:'ORDER',title:'',details:{}}),errors=ref({}),attempted=ref(true)
 const code=source.slice(source.indexOf('function validationErrors()'),source.indexOf('function clearSensitive()'))
 const validate=scope.run(()=>new Function('form','errors','attempted','watch',code+';return validationErrors')(form,errors,attempted,watch));t.after(()=>scope.stop());errors.value=validate()
 assert.deepEqual(Object.keys(errors.value),['title','medicationId','startDate','confirmed']);form.title='Synthetic order';assert.deepEqual(Object.keys(errors.value),['medicationId','startDate','confirmed']);form.details.medicationId=9;assert.deepEqual(Object.keys(errors.value),['startDate','confirmed']);form.details.startDate='2026-10-13';form.details.confirmed=true;assert.deepEqual(errors.value,{})
})
test('required-control association preserves other help and clears only its own error',()=>{
 const attrs=new Map([['aria-describedby','help-text']]),input={getAttribute:k=>attrs.get(k),setAttribute:(k,v)=>attrs.set(k,v),removeAttribute:k=>attrs.delete(k)},element={querySelector:()=>input}
 const code=source.slice(source.indexOf('function syncFieldError('),source.indexOf('const vCareFieldError'))
 const sync=new Function(code+';return syncFieldError')();sync(element,{value:{error:'Required',id:'care-entry-error-medicationId'}});assert.equal(attrs.get('aria-describedby'),'help-text care-entry-error-medicationId');assert.equal(attrs.get('aria-invalid'),'true');sync(element,{value:{error:'',id:'care-entry-error-medicationId'}});assert.equal(attrs.get('aria-describedby'),'help-text');assert.equal(attrs.has('aria-invalid'),false)
})

const require = createRequire(import.meta.url), base = new URL('../src/', import.meta.url)
function load(file, overrides = {}) {
  if (file in overrides) return overrides[file]
  if (file.endsWith('.css')) return {}
  let source = readFileSync(new URL(file, base), 'utf8')
  if (file.endsWith('.vue')) source = compileScript(parse(source).descriptor, { id: 'care-readiness', inlineTemplate: file !== 'components/CareEntryDialog.vue' }).content
  const module = { exports: {} }
  new Function('require', 'module', 'exports', transformSync(source, { format: 'cjs', loader: 'js' }).code)(id => {
    if (id in overrides) return overrides[id]
    if (id === 'vue') return Vue
    if (id.startsWith('@/')) return load(id.slice(2) + (path.extname(id) ? '' : '.js'), overrides)
    if (id.startsWith('.')) return load(path.posix.normalize(path.posix.join(path.posix.dirname(file), id)), overrides)
    return require(id)
  }, module, module.exports)
  return module.exports
}

test('照护弹窗同时收到打开状态和新类型时，首屏与提交都使用新类型', async t => {
  const scope = effectScope()
  t.after(() => scope.stop())
  const saved = []
  const component = load('components/CareEntryDialog.vue', {
    'element-plus': { ElMessage: { success() {} } },
    '@/components/visit-follow-up/AppointmentFollowUpPanel.vue': {},
    '@/components/visit-question/VisitQuestionActionDialog.vue': {},
    '@/api/visitQuestion': {},
    '@/composables/useVisitQuestion': { useVisitQuestion: () => ({ state: reactive({}), clear() {} }) },
    '@/utils/visitQuestionCopy': {},
    '@/utils/familyHealth': { localDateKey: () => '2026-01-05' },
    '@/utils/authSession': { captureAuthSession: () => ({}), isAuthSessionCurrent: () => true },
    '@/api/care': { saveCareItem: async data => saved.push(data) }
  }).default
  const storage = globalThis.localStorage
  globalThis.localStorage = { getItem: () => '7' }
  t.after(() => { globalThis.localStorage = storage })
  const props = reactive({ modelValue: false, kind: 'APPOINTMENT', row: null, patientId: 12 })
  const dialog = scope.run(() => component.setup(props, { expose() {}, emit() {} }))
  for (const kind of ['QUESTION', 'SYMPTOM', 'ORDER', 'HANDOVER', 'APPOINTMENT']) {
    // Vue 依次设置同一轮中的属性，打开标记可能先于类型到达。
    props.modelValue = true
    props.kind = kind
    await Vue.nextTick()
    assert.equal(dialog.form.kind, kind)
    assert.equal(dialog.form.title, '')
    if (kind === 'QUESTION') {
      dialog.form.title = '合成问题'
      dialog.form.details.description = '合成内容'
      await dialog.submit()
      assert.equal(saved.length, 1)
      assert.equal(saved[0].kind, kind)
      assert.equal(saved[0].patientId, 12)
      assert.deepEqual(saved[0].details, { description: '合成内容' })
    }
    if (kind === 'SYMPTOM') assert.ok(dialog.form.eventAt)
    props.modelValue = false
    await Vue.nextTick()
  }
})

const disabled = { code: 503, msg: 'Alert follow-up is not enabled.', data: { errorCode: 'FEATURE_DISABLED' } }
function fixture(t, { httpStatus = 200, payload = disabled } = {}) {
  const oldWindow = globalThis.window, oldStorage = globalThis.localStorage
  const messages = [], calls = [], host = new EventTarget()
  host.location = { pathname: '/monitoring', search: '', hash: '' }
  globalThis.window = host
  globalThis.localStorage = { getItem: key => key === 'userId' ? '7' : 'synthetic' }
  t.after(() => { globalThis.window = oldWindow; globalThis.localStorage = oldStorage })
  t.mock.method(console, 'error', () => {})
  const auth = { token: 'synthetic', actorId: '7', revision: 1 }
  let current = true
  const overrides = {
    'element-plus': { ElMessage: { error: message => messages.push(message) } },
    'utils/authSession.js': { captureAuthSession: () => auth, isAuthSessionCurrent: () => current, clearAuthSession() {}, readPermissionCache: () => ({}) },
    'utils/assistanceLogin.js': { captureAssistanceLoginRedirect: () => ({ protected: false }), ownsAssistanceLoginRedirect: () => true },
    'utils/requestContext.js': { captureRequestContext: () => ({}), isRequestContextCurrent: () => current, isProtectedAccessFailure: () => false },
    'utils/serverText.js': { localizePayload: value => value, localizeServerText: value => value }
  }
  const request = load('utils/request.js', overrides).default
  request.defaults.adapter = async config => {
    calls.push(config)
    const response = { status: httpStatus, statusText: 'Synthetic', headers: {}, data: payload, config }
    if (httpStatus >= 400) throw new axios.AxiosError('Synthetic HTTP failure', axios.AxiosError.ERR_BAD_RESPONSE, config, null, response)
    return response
  }
  overrides['utils/request.js'] = { __esModule: true, default: request }
  const api = load('api/measurementReadModel.js', overrides)
  return { request, api, messages, calls, overrides, auth, host, invalidate: () => { current = false } }
}

for (const httpStatus of [200, 503]) test(`measurement readers keep HTTP ${httpStatus} disabled responses inline while rejecting them`, async t => {
  const f = fixture(t, { httpStatus })
  for (const read of [() => f.api.trend({ patientId: 7 }), () => f.api.items({ patientId: 7 }), () => f.api.events(9, { patientId: 7 })]) {
    await assert.rejects(read, error => (error.data || error.response?.data?.data)?.errorCode === 'FEATURE_DISABLED')
  }
  assert.equal(f.calls.length, 3)
  assert.deepEqual(f.messages, [])
})

test('schema failures, access denials, unrelated endpoints and mutations still show their errors', async t => {
  const f = fixture(t)
  for (const config of [
    { url: '/alert-workflows/read-model/measurement-trend', method: 'get' },
    { url: '/alert-workflows/read-model/measurement-trend', method: 'post', measurementReadModel: true },
    { url: '/alert-workflows/9/close', method: 'get', measurementReadModel: true }
  ]) await assert.rejects(() => f.request(config))
  assert.equal(f.messages.length, 3)
  for (const [status, code] of [[503, 'SCHEMA_NOT_READY'], [403, 'ACCESS_DENIED'], [500, 'FEATURE_DISABLED']]) {
    f.request.defaults.adapter = async config => ({ status: 200, headers: {}, config, data: { code: status, data: { errorCode: code } } })
    await assert.rejects(() => f.api.trend({ patientId: 7 }))
  }
  assert.equal(f.messages.length, 6)
})

function trendReader(t, f, api = f.api) {
  const scope = Vue.effectScope(), patient = Vue.ref(7), permissions = Vue.ref(1)
  t.after(() => scope.stop())
  const { useMeasurementReadModel } = load('composables/useMeasurementReadModel.js', f.overrides)
  const reader = scope.run(() => useMeasurementReadModel('trend', patient,
    Vue.ref({ sourceType: 'BP_SELF_MONITOR', metric: 'BP', from: '2026-10-18', to: '2026-10-24' }), true,
    { api, permissions, capture: () => f.auth, isCurrent: () => true, permissionKey: () => permissions.value, events: f.host }))
  return { reader, patient, permissions }
}

test('an explicitly disabled capability skips trend calls and refresh checks the switch again', async t => {
  const f = fixture(t), paths = []
  let enabled = false
  f.request.defaults.adapter = async config => {
    paths.push(config.url)
    const data = config.url === '/alert-workflows/capabilities'
      ? { enabled }
      : { ...config.params, items: [], coverage: { scope: 'CURRENT_PAGE', consistency: 'NON_SNAPSHOT' } }
    return { status: 200, headers: {}, config, data: { code: 200, data } }
  }
  const { reader } = trendReader(t, f)
  await new Promise(resolve => setImmediate(resolve))
  assert.deepEqual(paths, ['/alert-workflows/capabilities'])
  assert.equal(reader.state.phase, 'disabled')
  enabled = true
  await reader.refresh()
  assert.equal(reader.state.phase, 'ready')
  assert.deepEqual(paths, ['/alert-workflows/capabilities', '/alert-workflows/capabilities', '/alert-workflows/read-model/measurement-trend'])
  assert.deepEqual(f.messages, [])
})

test('capability failure and unavailable trend storage stay retryable; denial is not a disabled feature', async t => {
  const f = fixture(t)
  let capability = {}, reads = 0
  const { reader } = trendReader(t, f, {
    trendAvailability: async () => capability,
    trend: async () => {
      reads++
      throw Object.assign(new Error('Unavailable'), { code: 503, data: { errorCode: 'READ_UNAVAILABLE' } })
    }
  })
  await new Promise(resolve => setImmediate(resolve))
  assert.equal(reader.state.phase, 'unavailable')
  assert.equal(reads, 0)
  capability = { code: 403, data: { errorCode: 'ACCESS_DENIED' } }
  await reader.refresh()
  assert.equal(reader.state.phase, 'denied')
  assert.equal(reads, 0)
  capability = { enabled: true }
  await reader.refresh()
  assert.equal(reader.state.phase, 'unavailable')
  assert.equal(reader.state.error, 'READ_UNAVAILABLE')
  assert.equal(reads, 1)
})

test('superseded capability checks cannot launch requests for old patients or permission scopes', async t => {
  const f = fixture(t), pending = [], reads = []
  const { reader, patient, permissions } = trendReader(t, f, {
    trendAvailability: ({ signal }) => new Promise(resolve => pending.push({ signal, resolve })),
    trend: async input => {
      reads.push(input.patientId)
      return { ...input, items: [], coverage: { scope: 'CURRENT_PAGE', consistency: 'NON_SNAPSHOT' } }
    }
  })
  patient.value = 8
  permissions.value++
  assert.equal(pending.length, 3)
  assert.equal(pending[0].signal.aborted, true)
  assert.equal(pending[1].signal.aborted, true)
  pending[2].resolve({ enabled: true })
  await new Promise(resolve => setImmediate(resolve))
  pending[0].resolve({ enabled: true })
  pending[1].resolve({ enabled: false })
  await new Promise(resolve => setImmediate(resolve))
  assert.deepEqual(reads, [8])
  assert.equal(reader.state.phase, 'ready')
  assert.equal(reader.state.data.patientId, 8)
})

test('the actual reader retains a localized disabled state without stale data or a toast', async t => {
  const f = fixture(t), scope = Vue.effectScope()
  // 开关在探测后关闭时，仍由真实读取响应决定最终展示。
  const read = f.request.defaults.adapter
  f.request.defaults.adapter = async config => config.url === '/alert-workflows/capabilities'
    ? { status: 200, headers: {}, config, data: { code: 200, data: { enabled: true } } }
    : read(config)
  t.after(() => scope.stop())
  f.overrides['api/measurementReadModel.js'] = f.api
  const { useMeasurementReadModel } = load('composables/useMeasurementReadModel.js', f.overrides)
  const reader = scope.run(() => useMeasurementReadModel('trend', Vue.ref(7), Vue.ref({ sourceType: 'BP_SELF_MONITOR', metric: 'BP', from: '2026-10-18', to: '2026-10-24' }), true,
    { capture: () => f.auth, isCurrent: () => true, permissionKey: () => '', events: f.host }))
  await new Promise(resolve => setImmediate(resolve))
  assert.equal(reader.state.phase, 'disabled')
  assert.deepEqual(reader.state.items, [])
  assert.equal(reader.state.data, null)
  assert.deepEqual(f.messages, [])
})

test('a disabled response from a retired account context is still discarded', async t => {
  const f = fixture(t)
  f.request.defaults.adapter = async config => {
    f.invalidate()
    return { status: 200, headers: {}, config, data: disabled }
  }
  await assert.rejects(() => f.api.trend({ patientId: 7 }), error => axios.isCancel(error))
  assert.deepEqual(f.messages, [])
})

for (const component of ['TrustedMeasurementTrend', 'MeasurementItemHistory']) test(`${component} presents disabled as a localized status rather than an error alert`, async () => {
  const empty = Vue.defineComponent({ render: () => null })
  const overrides = {
    'echarts/core': { use() {} }, 'echarts/renderers': { CanvasRenderer: {} }, 'echarts/charts': { ScatterChart: {} },
    'echarts/components': { GridComponent: {}, LegendComponent: {}, TooltipComponent: {} },
    'components/HealthChart.vue': empty, 'components/measurement-read-model/MeasurementSourceDialog.vue': empty,
    'composables/useMeasurementReadModel.js': { useMeasurementReadModel: () => ({ state: Vue.reactive({ phase: 'disabled', generation: 0, items: [], previous: [], nextCursor: null }), refresh() {}, clear() {}, deny() {} }) }
  }
  const app = Vue.createSSRApp(load(`components/measurement-read-model/${component}.vue`, overrides).default, { patientId: 7 })
  app.component('RouterLink', { render() { return Vue.h('a', this.$slots.default?.()) } })
  const html = await renderToString(app), text = load('utils/measurementReadModelCopy.js').measurementText('disabled')
  assert.ok(html.includes(text))
  if (component === 'TrustedMeasurementTrend') {
    assert.ok(html.includes(load('utils/measurementReadModelCopy.js').measurementText('rawRecords')))
    assert.doesNotMatch(html, /data-control="(?:from|to|source|metric)"/)
  }
  assert.match(html, /class="mr-notice" role="status"/)
  assert.doesNotMatch(html, /role="alert"/)
})
