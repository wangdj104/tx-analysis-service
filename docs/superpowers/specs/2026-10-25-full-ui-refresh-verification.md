# 全站 UI 改版验收记录

日期：2026-10-25

范围：现有 33 个 Vue 页面，中英文共 66 个页面文件；公共导航、主题、页面标题、表格、弹窗和静态演示样式同步调整。采用浅色、鼠尾草绿和更清楚的日常操作层级。

## 验证结果

- 改版前基准：英文 113/113，中文 105/105。
- 最终回归：英文 118/118，中文 110/110。新增导航分组保留入口、页头高度观察与清理测试，均经过失败到通过验证。
- 两版所有页面的 SFC 模板、脚本及样式均通过编译检查；视图业务脚本与原版逐字比较，仅新增标题组件导入、移除未使用的装饰图片导入。
- 独立代码审查已关闭两个问题：自定义品牌背景下的标题可读性、固定页头遮挡临床页签。另修复窄屏空表格提示被滚动区域裁切。
- 最终生产构建：英文、中文 `npm run build` 均通过，退出码均为 0；保留已有的分块大于 500kB 提示。

## 浏览器验证范围

使用仅监听本机的虚构数据接口与实际 Vue 应用，不连接生产。中文按下表访问了除旧 Dashboard 外的页面入口，重点检查 375px 布局；照护首页另检查 320px。桌面 1280px 检查照护、医疗记录、临床页签等。英文检查登录、概览、照护、医疗记录、用药、临床、导出及用户管理，并检查深色主题、搜索键盘选择、创建用户弹窗。

实际交互检查包含患者切换后的姓名/编号、健康记录弹窗、大字模式、搜索方向键与回车跳转。未在虚构接口执行实际业务写入。关闭的协作能力和未配置的读取接口显示原有不可用提示；这些检查不等于后端业务验收。计划、随访详情和执行报告检查了入口及禁用/空状态，未覆盖真实完整数据流程。

滚动复测：1280px 下页头底部 90.57px，临床页签顶部 91px；375px 下分别为 147.14px / 148px，没有遮挡。空表格提示宽度与可视表格宽度一致。

## 页面覆盖

下表每一项均已同步改动中英文文件，并完成编译验证。路径为中文版本前缀 /cn 之前的应用路径；示例编号仅用于虚构预览。

| 页面文件 | 入口 | 本次改动 |
|---|---|---|
| CareCenter.vue | /care | 日常操作前置、今日页签首位、预约与随访分区 |
| MonitoringCenter.vue | /monitoring | 概览标题、控制栏、指标和详情层级 |
| DoctorWorkspace.vue | /doctor-workspace | 医生摘要、收件箱和患者跟进布局 |
| NurseWorkspace.vue | /nurse-workspace | 护理患者选择和任务队列分区 |
| ClinicalWorkbench.vue | /clinical-workbench | 临床概览、工具栏、动态固定页签 |
| CareJourneyManager.vue | /care-journey | 连续照护标题和多业务页签布局 |
| FamilyHealthManager.vue | /family-health | 照护计划及任务分区 |
| Dashboard.vue | 无独立入口，/dashboard 已重定向 | 保留页面同步样式；仅编译验证 |
| CareExecutionReportView.vue | /care-plans/reports?patientId=90001 | 报告标题和打印边界 |
| CarePlanDetailRoute.vue | /care-plans/1 | 计划详情标题、返回和操作区 |
| AlertWorkflowDetailRoute.vue | /alert-workflows/1 | 随访详情标题、状态和返回区 |
| HealthAnalysisManager.vue | /health-analysis | 父级标题、页签、保留子页操作 |
| AlertManager.vue | /health-analysis?tab=alert | 告警工具栏和列表 |
| ComplicationTrackingManager.vue | /health-analysis?tab=complication | 跟踪列表和录入布局 |
| BpPatternManager.vue | /health-analysis?tab=bp-pattern | 分析标题、筛选和结果层级 |
| NutritionDiaryManager.vue | /health-analysis?tab=nutrition | 营养记录和表单 |
| NutritionAssessmentManager.vue | /health-analysis?tab=nutrition-assessment | 评估控制和表单 |
| HealthReportManager.vue | /health-analysis?tab=health-report | 报告与导出控制 |
| HealthAutomationManager.vue | /health-analysis?tab=automation | 分析配置及操作区 |
| DataExportManager.vue | /health-analysis?tab=data-export | 导出选项和主要操作 |
| BpSelfMonitorManager.vue | /bp-self-monitor | 测量记录标题和数据区 |
| MedicalRecordManager.vue | /medical-record | 记录筛选、表格、详情和上传入口 |
| MedicationManager.vue | /medication | 药品及用药子页、列表与弹窗 |
| DialysisManager.vue | /dialysis | 透析筛选、录入及分析布局 |
| DryWeightManager.vue | /dry-weight | 体重记录标题、操作和表格 |
| PatientManager.vue | /system/patient | 患者列表、创建及编辑表单 |
| UserManager.vue | /system/user | 用户列表和创建操作 |
| RoleManager.vue | /system/role | 角色列表与配置操作 |
| MenuManager.vue | /system/menu | 菜单列表及编辑入口 |
| AuditLogManager.vue | /system/audit | 审计筛选、工具栏与表格 |
| PlatformBrandingManager.vue | /system/branding | 品牌配置表单与预览 |
| NotificationSettings.vue | /settings/notifications | 通知渠道配置分区 |
| Login.vue | /login | 双语登录、手机布局与品牌区 |

## 兼容性与发布边界

保留已有 API、业务规则、权限、患者切换失效机制、深链接、未保存退出保护、表单校验和事件绑定。保留主题、品牌配置、大字模式、减少动态效果和打印样式。没有新增运行依赖，也没有修改后端、数据库或生产配置。

构建仍提示现有大分包超过 500kB；未调整警告阈值。未执行真实医疗数据的端到端写入测试。改版保存在 codex/full-ui-refresh 分支；本次未发布线上。

本地正式构建预览：http://127.0.0.1:5190/cn/care（中文）、http://127.0.0.1:5190/care（英文）。预览仅绑定本机，使用虚构数据，写入接口关闭；预览服务与夹具均位于忽略目录中，不进入应用构建或本次提交。
