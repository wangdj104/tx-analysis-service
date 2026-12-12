import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { parse, compileScript, compileStyle } from '@vue/compiler-sfc'
import { renderToString } from '@vue/server-renderer'
import { transformSync } from 'esbuild'
import * as Vue from 'vue'
import { questionText as t } from '../src/utils/visitQuestionCopy.js'

const read = path => readFileSync(new URL('../src/' + path, import.meta.url), 'utf8')
const questionApi = { contextTypes: ['CARE_APPOINTMENT'], questionId: Number }
const imports = {
  vue: Vue,
  'vue-router': { useRouter: () => ({ beforeEach: () => () => {} }) },
  '@/api/visitQuestion': questionApi,
  '@/utils/authSession': {},
  '@/utils/visitQuestionCopy': { questionText: t },
  './VisitQuestionDetail.vue': { render: () => null },
  './VisitQuestionActionDialog.vue': { render: () => null }
}
function load(source, deps) {
  const code = transformSync(source, { loader: 'js', format: 'cjs' }).code
  const mod = { exports: {} }
  new Function('require', 'module', 'exports', 'window', code)(name => deps[name], mod, mod.exports, new EventTarget())
  return mod.exports
}
const { useVisitQuestion } = load(read('composables/useVisitQuestion.js'), imports)
const { descriptor } = parse(read('components/visit-question/VisitQuestionPanel.vue'))
const script = compileScript(descriptor, { id: 'questions', inlineTemplate: true }).content
for (const style of descriptor.styles) {
  const result = compileStyle({ id: 'data-v-questions', source: style.content, scoped: style.scoped })
  assert.deepEqual(result.errors, [])
}
async function render(flow, locator) {
  // 用已加载的数据执行真实模板，跳过挂载时的第二轮初始化。
  const panel = load(script, { ...imports, '@/composables/useVisitQuestion': { useVisitQuestion: () => ({ ...flow, clear() {} }) } }).default
  return renderToString(Vue.createSSRApp(panel, { patientId: 1, active: false, locator }))
}
function fixture(ctx, availability, overrides = {}) {
  const calls = [], patient = Vue.ref(1)
  const api = {
    capabilities: async () => ({ patientId: 1, actorId: 2, availability, write: availability === 'READY' }),
    list: async (_, filter) => { calls.push(filter.state); return { items: [] } },
    legacy: async () => { calls.push('LEGACY'); return { items: [] } },
    context: async () => { calls.push('CONTEXT'); return { type: 'CARE_APPOINTMENT', id: 3, fingerprint: 'a'.repeat(64) } },
    ...overrides
  }
  const flow = useVisitQuestion(patient, {
    api, events: new EventTarget(), capture: () => ({ actorId: '2', token: 'test' }), isCurrent: () => true
  })
  ctx.after(() => flow.dispose())
  return { flow, api, calls, patient }
}

for (const availability of ['DISABLED', 'ABSENT']) {
  test(availability + ' displays ordinary records alone for direct and visit-linked views', async ctx => {
    const { flow, calls } = fixture(ctx, availability)
    for (const locator of [null, { patientId: 1, contextType: 'CARE_APPOINTMENT', contextId: 3 }]) {
      if (locator) await flow.selectContext(locator.contextType, locator.contextId)
      else await flow.load()
      assert.deepEqual(calls.splice(0), ['LEGACY'])
      assert.equal(flow.state.legacy.phase, 'loaded')
      const html = await render(flow, locator)
      for (const key of [availability, 'legacy', 'manual', 'empty']) assert.ok(html.includes(t(key)), key)
      for (const key of ['active', 'closed', 'unavailable', 'first', 'new']) assert.ok(!html.includes(t(key)), key)
    }
  })
}

test('schema mismatch and denied access show a single accurate state without lists or write controls', async ctx => {
  for (const status of ['INCOMPATIBLE', 'denied']) {
    const { flow, calls } = fixture(ctx, status, status === 'denied' ? { capabilities: async () => { throw { code: 403 } } } : {})
    await flow.load()
    assert.deepEqual(calls, [])
    const html = await render(flow)
    assert.ok(html.includes(t(status)))
    for (const key of ['empty', 'manual', 'active', 'legacy', 'unavailable']) assert.ok(!html.includes(t(key)), key)
  }
})

test('network failure has one retry and a successful retry clears the error', async ctx => {
  const { flow, api } = fixture(ctx, 'READY')
  const capabilities = api.capabilities
  api.capabilities = async () => { throw new Error('offline') }
  await flow.load()
  const html = await render(flow)
  assert.equal(html.split(t('unavailable')).length, 2)
  assert.ok(html.includes(t('retryLoad')))
  assert.ok(!html.includes(t('empty')))
  api.capabilities = capabilities
  await flow.load()
  assert.ok(!(await render(flow)).includes(t('unavailable')))
})

test('legacy read failure can recover without fabricated managed failures', async ctx => {
  const { flow, api } = fixture(ctx, 'DISABLED', { legacy: async () => { throw new Error('offline') } })
  await flow.load()
  const html = await render(flow)
  assert.equal(html.split(t('unavailable')).length, 2)
  assert.ok(!html.includes(t('empty')))
  api.legacy = async () => ({ items: [{ questionId: 9, patientId: 1, title: 'sample note' }] })
  await flow.loadPage('legacy')
  const recovered = await render(flow)
  assert.ok(recovered.includes('sample note'))
  assert.ok(!recovered.includes(t('unavailable')))
})

test('ready visit loads all lanes and dirty drafts block a refresh', async ctx => {
  const { flow, calls } = fixture(ctx, 'READY')
  await flow.selectContext('CARE_APPOINTMENT', 3)
  assert.deepEqual(calls, ['CONTEXT', 'ACTIVE', 'CLOSED', 'LEGACY'])
  const html = await render(flow)
  assert.ok(html.includes(t('active')) && html.includes(t('closed')))
  assert.ok(flow.begin('CREATE'))
  flow.state.dialog.draft.title = 'draft'
  await flow.load()
  assert.equal(flow.state.dialog.draft.title, 'draft')
  assert.ok(flow.state.navigationBlocked)
})

test('a late response cannot revive the previous patient or a dismissed capability', async ctx => {
  let finish
  const { flow, patient } = fixture(ctx, 'DISABLED', { legacy: () => new Promise(resolve => { finish = resolve }) })
  const loading = flow.load()
  await new Promise(resolve => setImmediate(resolve))
  patient.value = 4
  finish({ items: [{ questionId: 9, patientId: 1, title: 'previous' }] })
  await loading
  assert.equal(flow.state.availability, 'idle')
  assert.deepEqual(flow.state.legacy.items, [])
  assert.ok(!(await render(flow)).includes(t('unavailable')))
})

test('a storage change after the initial probe is not a transient request failure', async ctx => {
  const { flow } = fixture(ctx, 'DISABLED', { legacy: async () => {
    throw { response: { status: 503, data: { data: { errorCode: 'QUESTION_INCOMPATIBLE' } } } }
  } })
  await flow.load()
  const html = await render(flow)
  assert.ok(html.includes(t('INCOMPATIBLE')))
  assert.ok(!html.includes(t('retryLoad')))
  assert.ok(!html.includes(t('manual')))
})

test('a simultaneous shortcut and panel initialization share the check and still populate notes', async ctx => {
  let checks = 0
  const { flow, calls } = fixture(ctx, 'DISABLED', { capabilities: async () => {
    checks++
    return { patientId: 1, actorId: 2, availability: 'DISABLED' }
  } })
  await Promise.all([flow.load(), flow.loadCapabilities()])
  assert.equal(checks, 1)
  assert.deepEqual(calls, ['LEGACY'])
})
