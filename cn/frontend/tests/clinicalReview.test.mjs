import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { compileScript, parse } from '@vue/compiler-sfc'
import { transformSync } from 'esbuild'
import * as vue from 'vue'

const read = path => readFileSync(new URL('../src/' + path, import.meta.url), 'utf8')

test('report and export permissions use route identity even if menu labels change', () => {
  for (const [file, options, vital, pattern] of [
    ['DataExportManager', 'dataTypeOptions', 'bp_self_monitor', 'bp_analysis'],
    ['HealthReportManager', 'reportTypeOptions', 'bp_monitor', 'bp']
  ]) {
    const code = read('views/' + file + '.vue')
    const start = code.indexOf('const ' + options + ' = computed(')
    assert.ok(start >= 0)
    const end = code.indexOf('\n});', start)
    assert.ok(end > start)
    const choices = new Function('computed', 'hasMenu', code.slice(start, end + 4) + ';return ' + options + '.value')
    const values = paths => choices(vue.computed, path => paths.includes(path)).map(x => x.value)
    assert.ok(values(['/bp-self-monitor']).includes(vital))
    assert.ok(values(['/health-analysis?tab=bp-pattern']).includes(pattern))
    assert.deepEqual(values([]), [])
  }
})

// 使用实际组件的 setup 和计算属性，仅替换传输与会话依赖，不请求真实渠道。
function dialog(patientId) {
  const source = read('components/care-plan/AiAnalysisReviewDialog.vue')
  const script = compileScript(parse(source).descriptor, { id: 'review' })
  const module = { exports: {} }, calls = [], events = []
  const mocks = {
    vue: { ...vue, watch() {}, onMounted() {}, onUnmounted() {} },
    '@/utils/authSession': { captureAuthSession: () => ({}), isAuthSessionCurrent: () => true },
    '@/utils/request': async config => {
      assert.equal(config.url, '/health-analysis/automations/analysis/7/review')
      return { code: 200, data: { id: 7, patientId, reviewStatus: 'REVIEW_REQUIRED', analysisContent: 'sample' } }
    },
    '@/api/clinicalWorkbench': { reviewAnalysisDraft: async (...args) => {
      calls.push(args)
      return { code: 200, data: { reviewNotificationDelivered: false } }
    } }
  }
  const compiled = transformSync(script.content, { format: 'cjs' }).code
  new Function('require', 'module', 'exports', 'localStorage', compiled)(
    key => mocks[key], module, module.exports, { getItem: () => '3' })
  const state = module.exports.default.setup(
    { item: { sourceType: 'AI_ANALYSIS', sourceId: 7, patientId: 4 }, personal: true },
    { expose() {}, emit: (...args) => events.push(args) })
  return { state, calls, events }
}

test('preview and acknowledgement gate decisions, even when two submissions race', async () => {
  const { state, calls, events } = dialog(4)
  await state.load()
  await state.submit('APPROVED', true)
  assert.equal(calls.length, 0)
  state.acknowledged.value = true
  await Promise.all([state.submit('APPROVED', true), state.submit('REJECTED')])
  assert.equal(calls.length, 1)
  assert.deepEqual(calls[0].slice(0, 3), [7, true, true])
  assert.deepEqual(events, [['reviewed', 7, false]])
  assert.equal(state.canSubmit.value, false)
})

test('a preview for another patient never enables approval', async () => {
  const { state, calls } = dialog(5)
  await state.load()
  assert.equal(state.preview.value, null)
  state.acknowledged.value = true
  await state.submit('APPROVED', true)
  assert.equal(calls.length, 0)
})
