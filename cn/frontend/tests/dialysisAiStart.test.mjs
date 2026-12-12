import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { parse, compileScript, compileTemplate } from '@vue/compiler-sfc'
import * as Vue from 'vue'
import { transformSync } from 'esbuild'
import { canAccessWorkspace } from '../src/utils/workspaceAccess.js'

const filename = 'DialysisManager.vue'
const source = readFileSync(new URL('../src/views/' + filename, import.meta.url), 'utf8')
const { descriptor } = parse(source, { filename })
const script = compileScript(descriptor, { id: 'dialysis' })
const code = transformSync(script.content, { loader: 'js', format: 'cjs' }).code

// 仅运行实际 Vue 页面逻辑。所有接口都由本地模拟函数替代，不向外部发送请求。
function page(t, overrides = {}) {
  const route = Vue.reactive({ query: { tab: 'ai' } }), patient = Vue.ref(1)
  const calls = [], messages = [], history = [], records = []
  const permission = {menuPaths:['/dialysis?tab=ai'], roleCodes:[]}
  const mounted = [], unmounted = [], host = Object.assign(new EventTarget(), {innerWidth: 1024})
  const ai = {
    analyzeDialysis: async (...params) => { calls.push(params); return {code:200, data:{rawText:'draft'}} },
    listHistory: async (...params) => { history.push(params);return {code:200,data:[]} },
    ...overrides
  }
  const modules = {
    vue: { ...Vue, onMounted: f=>mounted.push(f), onUnmounted: f=>unmounted.push(f) },
    'vue-router': { useRoute:()=>route, useRouter:()=>({}) },
    'element-plus': { ElMessage:{ error:msg=>messages.push(msg), warning:msg=>messages.push(msg) } },
    'echarts/core': { use() {} },
    '@/api/ai.js': ai,
    '@/api/dialysis.js': { listRecords:async (...params)=>{ records.push(params); return { code:200,data:[] } } },
    '@/api/patient': { getPatientNames:async()=>({code:200,data:[]}) },
    '@/composables/useTableColumns': {useTableColumns:()=>({})},
    '@/composables/useCurrentPatient': { useCurrentPatient:()=>({currentPatientId:patient}) },
    '@/utils/authSession': { readPermissionCache:()=>permission },
    '@/utils/workspaceAccess': { canAccessWorkspace }
  }
  const mod={exports:{}}, scope=Vue.effectScope()
  new Function('require','module','exports','window',code)(key=>modules[key] || {}, mod, mod.exports, host)
  const view=scope.run(()=>mod.exports.default.setup({}, {expose(){}}))
  mounted.forEach(f=>f())
  t.after(()=>{ unmounted.forEach(f=>f());scope.stop() })
  return { view, route, patient, permission, calls, messages, history, records, host }
}

test('AI entry, tab changes, time filters and patient switches never request a new analysis', async t => {
  const {view,route,patient,calls,records,history} = page(t)
  assert.equal(calls.length,0)
  assert.equal(records.length,0)
  route.query.tab='data'
  assert.equal(records.length,1)
  route.query.tab='ai'
  view.currentTimeValue.value='2026-04'
  view.onTimeChange()
  patient.value=2
  await Vue.nextTick()
  assert.equal(calls.length,0)
  assert.equal(records.length,1)
  view.toggleAiHistory()
  assert.deepEqual(history,[['month','2026-04',2]])
  assert.equal(calls.length,0)
})

test('one user click sends one request and late results stay with the original patient', async t => {
  let resolve, sent=0
  const {view,patient}=page(t,{analyzeDialysis:()=>{sent++;return new Promise(done=>{resolve=done})}})
  const pending=view.loadAiAnalysis()
  assert.equal(view.aiLoading.value,true)
  void view.loadAiAnalysis()
  assert.equal(sent,1)
  patient.value=2
  resolve({code:200,data:{rawText:'previous'}})
  await pending
  assert.equal(view.aiResult.value,'')
  assert.equal(view.currentAiResult.value,null)
  assert.equal(view.aiLoading.value,false)
  assert.equal(sent,1)
})

test('no selection or denied menu prevents analysis and history reads', async t => {
  const {view,patient,permission,calls,history}=page(t)
  patient.value=null
  await view.loadAiAnalysis()
  permission.menuPaths=[]
  patient.value=2
  await view.loadAiAnalysis()
  view.toggleAiHistory()
  assert.equal(calls.length,0)
  assert.equal(history.length,0)
  permission.roleCodes=['admin']
  await view.loadAiAnalysis()
  assert.equal(calls.length,1)
  assert.equal(view.aiResult.value,'draft')
})

test('a rejected request returns to the start state without a second error or saved draft', async t => {
  const {view,messages}=page(t,{analyzeDialysis:async()=>{throw Error('simulated rejection')}})
  await view.loadAiAnalysis()
  assert.deepEqual(messages,[])
  assert.equal(view.aiLoading.value,false)
  assert.equal(view.aiResult.value,'')
  assert.equal(view.currentAiResult.value,null)
})

test('the AI page has its own primary heading and explicit start control', () => {
  const result=compileTemplate({id:'dialysis',filename,source:descriptor.template.content,compilerOptions:{bindingMetadata:script.bindings}})
  assert.deepEqual(result.errors,[])
  assert.match(source, /<h1 class="ai-hero-title">/)
  assert.match(source, /@click="loadAiAnalysis"/)
})
