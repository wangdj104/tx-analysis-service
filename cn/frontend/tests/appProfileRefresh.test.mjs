import assert from 'node:assert/strict'
import test from 'node:test'
import { readFileSync } from 'node:fs'
import { parse, compileScript, compileTemplate } from '@vue/compiler-sfc'
import { resolveWorkspaceEntry, isNarrowCareRoute } from '../src/utils/workspaceAccess.js'

const read = file => readFileSync(new URL('../src/' + file, import.meta.url), 'utf8')
const script = file => {
  const { descriptor } = parse(read(file))
  compileScript(descriptor, { id: 'profile-refresh' })
  return descriptor.scriptSetup.content
}
const app = script('App.vue')
const routerKey = app.match(/const routerViewKey = ref\(.*\);/)[0]
const viewReady = app.match(/const protectedViewReady = ref\(.*\);/)[0]
const specialty = app.match(/async function refreshSpecialtyScope\(\) \{[\s\S]*?\n\}/)[0]
const reset = app.match(/function resetNavState\(options = \{\}\) \{[\s\S]*?\n\}/)[0]
const retire = app.match(/function retireProtectedView\(\) \{[\s\S]*?\n\}/)[0]
const auth = read('utils/authSession.js').replaceAll('export ', '')
const requests = read('utils/requestContext.js').replace(/^import .*$/m, '').replaceAll('export ', '')
const menuLoad = app.match(/const loadUserMenus = async \(\) => \{[\s\S]*?\n\};/)[0]
const patientLoader = source => source.match(/async function loadPatientList\(\) \{[\s\S]*?\n\}/)[0]

// 运行真实的菜单、会话与请求判断代码，仅替换界面依赖和网络读取。
function workspace() {
  const values = new Map([['token', 'session-a'], ['userId', '7'], ['username', 'test'], ['realName', 'example']])
  const storage = {
    getItem: key => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: key => values.delete(key)
  }
  const events = new EventTarget()
  const api = {
    user: { id: 7, username: 'test', realName: 'example' },
    role: 'patient', paths: ['/care'], reads: 0,
    patients: async () => ({ code: 200, data: [{id: 11}] })
  }
  const create = new Function('window', 'localStorage', 'api', 'resolveWorkspaceEntry', 'isNarrowCareRoute', auth + '\n' + requests + `
    const console = {error() {}}\n    const ref = value => ({ value }), route = {path:'/care', fullPath: '/care', meta: {}}
    ${routerKey}
    ${viewReady}
    const systemMenu=ref(null), rawNavItems=ref([]), userInfo=ref({}), userMenus=ref([])
    const appPatientList=ref([]), menuLoadError=ref(''), menusLoading=ref(false)
    let menuRequestEpoch=0, patientRequestEpoch=0, profileContinuation=null, appDisposed=false, navFreshRequired=false
    const getUserInfo = async () => api.getUserInfo ? api.getUserInfo() : ({ code:200, data:{user:{...api.user},roles:[{roleCode:api.role}],menus:api.paths.map(menuPath=>({menuPath,menuName:menuPath,parentId:0}))}})
    const getPatientNames = () => {api.reads++;return api.patients()}
    const currentPatientId=ref(null), specialtyScope=ref(null), privacyAccessBlocked=ref(false)
    const resetLocalPatientContext = () => { api.patient=currentPatientId.value=null }
    const setPatientList = rows => { api.patient=currentPatientId.value=rows[0]?.id??null }
    const router={isReady:async()=>{},replace:async path=>{await api.beforeRedirect?.();route.path=route.fullPath=path}}
    const resolveNavIcon=()=>({}), getEnglishMenuLabel=path=>path
    const normalizeWorkspaceMenus=items=>items, getDefaultMenus=()=>[]
    const refreshCarePlanNavigation=()=>{}, checkAccessContext=()=>{}
    const loadPatientSpecialtyScope=async()=>({}), knownSpecialtyPath=path=>path==='/dialysis', specialtyPathAllowed=()=>!api.specialtyDenied
    const cancelSessionReload=()=>{},closePatientSwitchToast=()=>{},clearPatientSpecialtyScope=()=>{}
    const carePlanNavigationEnabled=ref(false),alertWorkflowNavigationEnabled=ref(false)
    let specialtyEpoch=0,privacyRecoveryEpoch=0,privacyRevision=null,carePlanNavController=null
    ${specialty}
    ${reset}
    ${retire}
    ${patientLoader(app)}
    ${menuLoad}
    return {route,routerViewKey,protectedViewReady,menusLoading,retireProtectedView,privacyAccessBlocked,loadUserMenus,captureRequestContext,isRequestContextCurrent,saveAuthSession,readPermissionCache,userMenus,appPatientList,menuLoadError}
  `)
  return { ...create(events,storage,api,resolveWorkspaceEntry,isNarrowCareRoute), api, events }
}

test('first and repeated menu loads keep a same-profile patient read alive and still refresh lists', async () => {
  const w = workspace(), original = w.captureRequestContext({url:'/patient/names'})
  await w.loadUserMenus()
  assert.equal(w.menuLoadError.value, '')
  assert.equal(w.isRequestContextCurrent(original), true)
  assert.deepEqual(w.readPermissionCache().menuPaths, ['/care'])
  const menus = w.userMenus.value
  await w.loadUserMenus()
  assert.equal(w.isRequestContextCurrent(original), true)
  assert.equal(w.userMenus.value, menus)
  assert.equal(w.api.reads, 2)
  assert.equal(w.api.patient, 11)
})

test('real profile and role changes invalidate old reads and update the menu', async () => {
  const w = workspace()
  await w.loadUserMenus()
  const first = w.captureRequestContext({url:'/patient/names'})
  w.api.user.realName = 'changed'
  await w.loadUserMenus()
  assert.equal(w.isRequestContextCurrent(first), false)
  const next = w.captureRequestContext({url:'/patient/names'})
  w.api.role = 'doctor'
  w.api.paths = ['/doctor-workspace']
  w.api.patients = async () => ({ code:200, data:[] })
  await w.loadUserMenus()
  assert.equal(w.isRequestContextCurrent(next), false)
  assert.deepEqual(w.readPermissionCache().roleCodes, ['doctor'])
  assert.deepEqual(w.userMenus.value, ['/doctor-workspace'])
  assert.equal(w.api.patient, null)
})

test('another account or a cross-tab permission revision invalidates pending patient responses', async () => {
  const w = workspace()
  let resolve
  w.api.patients = () => new Promise(done => { resolve=done })
  const pending = w.loadUserMenus()
  await new Promise(done => setImmediate(done))
  w.saveAuthSession({token:'session-b',userId:8})
  resolve({ code:200, data:[{id:8}] })
  await pending
  assert.deepEqual(w.appPatientList.value, [])
  assert.equal(w.readPermissionCache(), null)
  const next = w.captureRequestContext({url:'/patient/names'})
  w.events.dispatchEvent(Object.assign(new Event('storage'), {key:'permissionSession'}))
  assert.equal(w.isRequestContextCurrent(next), false)
})

for (const name of ['MedicationManager','DialysisManager']) {
  test(name + ' ignores cancelled patient reads and does not log error payloads', async () => {
    const loader = patientLoader(script('views/' + name + '.vue'))
    const calls = [], error = {code:'ERR_CANCELED',config:{private:'private-input'}}
    const load = new Function('getPatientNames','console',
      'const viewActive=true,disposed=false,medicationDeepLink={value:false};' + loader + ';return loadPatientList'
    )(async()=>{throw error}, {error:(...values)=>calls.push(values)})
    await load()
    assert.equal(calls.length, 0)
    error.code='ERR_BAD_RESPONSE';error.response={status:503}
    await load()
    assert.equal(calls.length, 1)
    assert.ok(JSON.stringify(calls).includes('503'))
    assert.ok(!JSON.stringify(calls).includes('private-input'))
  })
}

test('startup waits for menus and the selected patient without rewriting the initial or selected-patient key', async () => {
  const w=workspace(), key=w.routerViewKey.value
  let finish
  w.api.patients=()=>new Promise(resolve=>{finish=resolve})
  const pending=w.loadUserMenus()
  await new Promise(done=>setImmediate(done))
  assert.equal(w.menusLoading.value,true)
  assert.equal(w.protectedViewReady.value,false)
  assert.equal(w.routerViewKey.value,key)
  finish({code:200,data:[{id:11}]})
  await pending
  assert.equal(w.protectedViewReady.value,true)
  w.routerViewKey.value='patient-switch'
  w.api.patients=async()=>({code:200,data:[{id:11}]})
  await w.loadUserMenus()
  assert.equal(w.routerViewKey.value,'patient-switch')
})

test('a menu error can be retried, then an empty grant list still allows the care entry', async () => {
  const w=workspace()
  w.api.getUserInfo=async()=>({code:500})
  await w.loadUserMenus()
  assert.ok(w.menuLoadError.value)
  assert.equal(w.menusLoading.value,false)
  assert.equal(w.protectedViewReady.value,false)
  w.api.getUserInfo=null
  w.api.paths=[]
  await w.loadUserMenus()
  assert.equal(w.route.path,'/care')
  assert.equal(w.protectedViewReady.value,true)
  assert.equal(w.menuLoadError.value,'')
})

test('priority patient links are preserved and a specialty rejection waits for the redirect', async () => {
  const linked=workspace()
  linked.route.path='/care-plans/reports'
  linked.route.fullPath='/care-plans/reports?patientId=8'
  await linked.loadUserMenus()
  assert.equal(linked.route.fullPath,'/care-plans/reports?patientId=8')
  assert.equal(linked.api.patient,undefined)
  assert.equal(linked.protectedViewReady.value,true)
  const w=workspace()
  w.route.path=w.route.fullPath='/dialysis'
  w.api.paths=['/dialysis']
  w.api.specialtyDenied=true
  let finish
  w.api.beforeRedirect=()=>new Promise(resolve=>{finish=resolve})
  const pending=w.loadUserMenus()
  await new Promise(done=>setImmediate(done))
  assert.equal(w.protectedViewReady.value,false)
  finish()
  await pending
  assert.equal(w.route.fullPath,'/monitoring')
  assert.equal(w.protectedViewReady.value,true)
})

test('a revoked view cannot be reopened by an earlier patient response', async () => {
  const w=workspace()
  let finish
  w.api.patients=()=>new Promise(resolve=>{finish=resolve})
  const pending=w.loadUserMenus()
  await new Promise(done=>setImmediate(done))
  w.retireProtectedView()
  const key=w.routerViewKey.value
  finish({code:200,data:[{id:12}]})
  await pending
  assert.equal(w.privacyAccessBlocked.value,true)
  assert.equal(w.protectedViewReady.value,false)
  assert.equal(w.routerViewKey.value,key)
  assert.deepEqual(w.appPatientList.value,[])
})

test('login renders immediately while protected views wait, with loading and retry states', () => {
  const {descriptor}=parse(read('App.vue'))
  const template=descriptor.template.content
  assert.deepEqual(compileTemplate({id:'app',filename:'App.vue',source:template}).errors,[])
  assert.ok(template.includes('v-else-if="route.meta.hideNav || protectedViewReady"'))
  assert.ok(template.includes('data-testid="workspace-loading"'))
  assert.ok(template.includes('@click="loadUserMenus"'))
})

test('the first protected navigation after login waits for the current account, not a prior menu', async () => {
  const w=workspace()
  w.saveAuthSession({token:'session-b',userId:8,username:'new',realName:'profile'})
  w.api.user={id:8,username:'new',realName:'profile'}
  w.api.paths=[]
  let finish
  w.api.getUserInfo=()=>new Promise(resolve=>{finish=resolve})
  const pending=w.loadUserMenus()
  assert.equal(w.menusLoading.value,true)
  assert.equal(w.protectedViewReady.value,false)
  assert.equal(w.api.reads,0)
  finish({code:200,data:{user:w.api.user,roles:[],menus:[]}})
  await pending
  assert.equal(w.protectedViewReady.value,true)
  assert.equal(w.api.reads,1)
  assert.deepEqual(w.readPermissionCache().menuPaths,[])
})

test('an account mismatch cannot reuse previously verified access', async () => {
  const w=workspace()
  await w.loadUserMenus()
  w.api.user.id=9
  await w.loadUserMenus()
  assert.equal(w.protectedViewReady.value,false)
  assert.ok(w.menuLoadError.value)
})
