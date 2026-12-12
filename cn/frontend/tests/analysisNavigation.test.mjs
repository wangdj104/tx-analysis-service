import assert from 'node:assert/strict'
import test from 'node:test'
import { readFileSync } from 'node:fs'
import { parse, compileScript } from '@vue/compiler-sfc'
import * as Vue from 'vue'
import { renderToString } from 'vue/server-renderer'

const source = name => readFileSync(new URL('../src/views/' + name + '.vue', import.meta.url), 'utf8')
const { descriptor } = parse(source('HealthAnalysisManager'))
const { bindings } = compileScript(descriptor, { id: 'analysis-navigation' })
const render = Vue.compile(descriptor.template.content)
const pages = {
  complication: 'ComplicationTrackingManager',
  alert: 'AlertManager',
  'bp-pattern': 'BpPatternManager',
  nutrition: 'NutritionDiaryManager',
  'nutrition-assessment': 'NutritionAssessmentManager',
  'health-report': 'HealthReportManager',
  'data-export': 'DataExportManager',
  automation: 'HealthAutomationManager'
}

// 使用父页面的实际模板和路由选择逻辑，记录首屏创建的业务组件。
async function firstPage(tab) {
  const mounted = []
  const components = Object.fromEntries(Object.values(pages).map(name => [name, {
    setup() {
      mounted.push(name)
      return () => Vue.h('h1', name)
    }
  }]))
  const dependencies = { ...Vue, ...components, useRoute: () => ({ query: { tab } }),
    WorkspacePageHeader: () => Vue.h('h1', 'header') }
  const imports = Object.keys(bindings).filter(key => key in dependencies)
  const setup = new Function(...imports, descriptor.scriptSetup.content.replace(/^import .*$/gm, '') +
    '\nreturn { ' + Object.keys(bindings).join(',') + ' }')
  const app = Vue.createSSRApp({ components: { ...components, WorkspacePageHeader: dependencies.WorkspacePageHeader }, render, setup: () => setup(...imports.map(key => dependencies[key])) })
  for (const name of ['el-container', 'el-main', 'el-tag']) app.component(name, (_, { slots }) => slots.default())
  const html = await renderToString(app)
  assert.deepEqual(mounted, [pages[tab] || pages.complication])
  assert.equal((html.match(/<h1>/g) || []).length, 1)
}

test('分析与报告每个入口首次渲染只创建目标页，不重复添加标题', async () => {
  for (const key of ['health-report', ...Object.keys(pages).filter(k => k !== 'health-report'), undefined, 'unknown']) {
    await firstPage(key)
  }
  for (const name of Object.values(pages)) {
    assert.match(source(name), /<WorkspacePageHeader\b/)
    assert.doesNotMatch(source(name), /:heading-level="2"/)
  }
})
