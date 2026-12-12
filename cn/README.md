# 澄心健康

[English](../README.md) · **简体中文** · [英文演示](https://wangdj104.github.io/tx-analysis-service/) · [中文演示](https://wangdj104.github.io/tx-analysis-service/cn/)

澄心健康是一个连接医生、患者与家属的开源连续健康管理平台。平台围绕同一份纵向健康档案，整合医生复核、照护计划、日常指标、用药依从、医疗记录、透析、营养、预警和家庭协作，同时明确区分 AI 辅助信息与医生诊断。

[![后端](https://img.shields.io/badge/backend-Spring%20Boot-6DB33F)](pom.xml)
[![前端](https://img.shields.io/badge/frontend-Vue%203-42B883)](frontend/package.json)
[![许可证：MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

> 本项目用于记录和整理健康信息，不提供疾病诊断，也不能替代专业医疗建议。

## 为什么选择澄心健康

很多健康管理问题并不是发生在医院内，而是发生在两次就诊之间：指标散落在不同设备和表格中，用药计划与实际执行脱节，家属通过聊天工具交接，医生难以及时看见真正需要关注的变化。澄心健康把这些碎片连接成一条可共享、可授权、可追溯的连续照护链路。

- **对医生：**减少重复收集信息的时间，优先呈现异常和逾期事项，对导入记录及 AI 辅助结果进行人工复核，并量化随访执行情况。
- **对患者：**清楚知道今天该做什么，低负担记录健康数据，统一保存预约、医嘱、问诊和报告，形成属于自己的连续健康档案。
- **对家属与照护者：**在明确授权范围内协同用药、测量、预约和交接，既能及时参与，又不会看到不应开放的隐私内容。
- **对医疗机构：**沉淀标准化院外管理流程，提高随访完成率和数据质量，保留完整操作痕迹，并以机构自己的品牌对外提供服务。

平台坚持**医疗专业人员在环**：系统可以自动生成提醒、识别阈值异常、汇总趋势和整理复核队列，但诊断、治疗调整、处方决策以及 AI 内容发布仍由医生负责。

## 一个平台，角色分工

| 角色 | 核心工作台 | 主要价值 |
| --- | --- | --- |
| 医生 | 分配患者、风险队列、临床复核、照护计划、排班与报表 | 把时间用于异常处置、临床判断和持续随访 |
| 患者 | 今日计划、指标记录、服药打卡、预约、问诊与档案 | 明确下一步行动，持续积累个人健康记录 |
| 家属／照护者 | 共享任务、代录、提醒、交接与急救卡 | 在清晰权限边界内安全协同照护 |
| 护理 | 有效分配且明确授权的计划跟进 | 代录执行与困难，将临床复核交给医生 |
| 管理员 | 账号、角色、菜单、品牌、通知渠道与审计 | 运营可配置、可追踪的多角色健康平台 |

## 产品能力

- 医生、患者、家属、护理和管理员拥有不同的工作台、菜单与数据范围。
- 医生工作台支持已分配患者、重点风险、临床笔记、照护计划，以及对导入记录和 AI 辅助分析的人工复核。
- 家庭照护工作台：患者切换、每日任务、照护交接、共享照护、症状跟踪和就诊问题。
- 用药管理：药品库、用药记录、提醒、服药确认、库存、补货和低库存预警。
- 血压血糖：日常记录、个人目标、健康时间线和 CSV 导出。
- 医疗记录：报告上传、附件、可选 OCR、结构化结果、异常复核和趋势图。
- 透析管理：透析记录、排班、干体重、文本导入、统计和 AI 辅助分析。
- 营养日记与评估、并发症跟踪、预警规则、健康报告和定时分析。
- 企业微信／钉钉机器人通知、浏览器通知、通知渠道和操作审计。
- 账号、角色、菜单、权限、隐私脱敏、备份和恢复。

## 覆盖的完整医疗照护场景

- **日常慢病管理：**血压、血糖、血氧、体重、心率等指标录入，阈值预警、趋势复核、用药清单、服药打卡、漏服升级和周期随访任务。
- **预约与复诊：**医生可预约时段、预约、改约、取消、三方共享日程、诊后小结、电子处方留档、复诊提醒和历史就诊时间轴。
- **远程问诊：**医生、患者、家属三方图文实时刷新，语音／视频 WebRTC 会话，结构化症状描述、报告附件、问诊归档和转科建议。
- **住院与术后康复：**治疗计划、检查和用药安排、康复打卡、伤口与引流记录、出院医嘱和异常症状升级。
- **居家照护与急救：**多照护者分级权限、轮班交接、照护日志、用药库存、一键呼救，以及可离线查看的关键医疗信息卡。
- **儿童、孕产与心理健康：**生长记录、疫苗计划、孕产时间轴、多监护人协作、心理量表、定期推送和私密可见范围。
- **隐私与运营：**患者自主授权、多医生访问控制、脱敏导出、操作审计、医生排班、患者分组，以及随访完成率、服药依从率和指标达标率统计。

## 协作照护计划

应用已实现“医生发布 → 患者／家属记录 → 护理跟进 → 医生复核”的闭环，包含私密草稿、发布版本、一次性行动项、代录回执、求助与历史记录。护理是独立角色，通过[受限跟进队列](docs/USER_GUIDE.md#44-协作医生计划事项)工作；必须同时具有有效患者分配及明确的 `CARE_PLAN` 授权。家庭成员身份本身不提供计划权限，管理员角色也不提供临床操作权。

`CARE_PLAN_ENABLED` 默认 `false`，安装增量迁移不会启用功能。[发布证据](docs/CARE_PLAN_COLLABORATION_RELEASE.md)及[机器可读证据](../docs/verification/care-plan-collaboration.json)区分已实现、本地验证、最终真实 MySQL／浏览器验收、公开演示核验与部署。最终运行时 `af06584b655b875ebfd16d0482a9712a99dc6cec` 的真实 MySQL、每语言十个浏览器场景与七个 CI 任务全部通过，包含备份契约及双语 Logo／默认保存修正。所列最终角色录屏／截图已验证。证据文档提交由 Git 历史定位，并须保留已测试运行时身份。后端尚未生产部署或启用。真实通知供应商投递及临床效果未经验证。

## 照护执行与就诊准备

只读报告将新读取的当前事项快照与所选期间内记录的活动分开，默认期间为所选时区最近 30 个日历日期。记录所有者、获授权家属、有效分配医生及单独获授权护理可准备英文或简体中文 HTML／PDF、当前事项 CSV 和期间事件 CSV。数量、原文、代录身份及待复核时长明确展示，不计算临床效果或完成率。

`CARE_PLAN_ENABLED` 仍默认 `false`，后端尚未生产部署或启用。已审阅候选 CI 及原生 MySQL／浏览器门槛通过，仅测试稳定对话框捕获修正已审阅／发布，同源软件／导出及有限视觉／媒体验收经一次披露的 CN任务重跑通过，仅证据文档发布另行核对。详见[报告指南](docs/USER_GUIDE.md#45-照护执行与就诊准备)、[报告发布证据](docs/CARE_EXECUTION_REPORT_RELEASE.md)与[机器可读证据](../docs/verification/care-execution-report.json)中的验证层次和限制。现有公开静态演示仍为前期虚构场景展示，本期没有新增执行报告模拟器。

## 测量异常随访（阶段 A）

已实现“测量 → 明确负责人接手 → 处理凭据 → 本人／协助反馈 → 有原因关闭”，独立 `ALERT_WORKFLOW_ENABLED=false` 默认关闭。两条原有测量入口与现有角色页面接入，保留更正、撤销授权、超时等历史路径。护士仍需有效指派及明确 `MEASUREMENTS` 授权，不附带 `CARE_PLAN` 或临床关闭权；临床关闭仅由当前指派医生完成。

[发布检查点](docs/ALERT_WORKFLOW_RELEASE.md)与[机器核验记录](../docs/verification/alert-workflow.json)分别记录真实服务＋H2、真实 Vue＋模拟 API 的证据：封存源922eaac的新后端两版各389、前端106／98及两版构建通过。集中修复的独立定向复核待完成，真实MySQL5.7.18、实际Java8、浏览器／真实HTTP、恢复及供应商验收仍为 **NOT_RUN**；没有部署或宣称全部路线完成。原始数值／单位可见，缺少权威比较单位时暂不显示归一化比较值／阈值数值。当前生产 Compose 已从 `.env.production` 转发 `ALERT_WORKFLOW_ENABLED`，默认 `false`；详见[运维交接](docs/OFFLINE_DEPLOYMENT.md)。

## 跨模块时间线、专项跟进与恢复

家庭健康时间线现将有权查看的测量、异常跟进、已发布照护计划事项、服药事实、出入库、家庭协作和紧急求助串联展示，保留来源与当前处理状态，可返回原模块继续操作。通知送达不会标记为已执行；每个所选日期范围最多读取最新 200 条当前有权查看的事实。

康复、营养、透析、妇幼与心理页面复用已有协作计划，记录执行、求助或漏做、人工修订与阶段复核。报告来源核验和医生复核保持独立；医生决定需要有效医生身份及当前患者指派。

共享请求边界会丢弃旧账号、旧患者及旧授权响应。家庭导入关闭历史提醒并明确有限覆盖范围；另有独立的完整数据库与附件恢复演练，校验副本后仍禁止恢复副本带着旧授权和通知队列启动。操作步骤见[隔离恢复说明](docs/OFFLINE_DEPLOYMENT.md#isolated-restore)。

## 产品设计原则

1. **一份连续健康档案：**指标、治疗事件、问诊和文档都关联到同一患者时间轴。
2. **异常优先：**工作台优先呈现逾期任务、异常指标、不完整记录和等待审核的 AI 内容。
3. **授权明确、最小权限：**系统角色权限与患者级授权相互独立，患者可查看并撤销授权。
4. **自动化但不越过临床边界：**提醒、汇总和任务生成可以自动执行，重要临床变更保留人工确认。
5. **全过程留痕：**敏感数据查看与修改、审核决定和通知投递均可追溯。
6. **品牌可配置：**无需复制代码即可配置平台 Logo、平台名称、机构名称、所有权文字和页面背景色。

## 静态演示

仓库内提供使用虚构数据、无需后端的双语交互式产品演示：

- **中文：**[在线体验](https://wangdj104.github.io/tx-analysis-service/cn/) · [源文件](demo/index.html)
- **English:** [Live demo](https://wangdj104.github.io/tx-analysis-service/) · [source](../demo/index.html)

演示可切换医生、患者、家属、护理和管理员身份，以模拟数据展示 40 项工作流示例，包括慢病、预约、问诊、康复、照护、急救、儿童孕产、心理健康、权限和运营。操作仅更新当前标签页的演示状态与审计事件，不发送网络请求，不执行真实临床处理；模拟展示不代表正式系统所有场景均已验收。请查看[功能审查报告与验证边界](../docs/FUNCTIONAL_AUDIT_20260922.md)。

## 中英文目录约定

仓库根目录是英文版，`cn/` 是完整中文版，包含后端、前端、SQL、文档和静态演示。迭代功能时请在同一个提交中同步更新两套版本；协议字段、权限标识、表名和 API 路径保持一致，仅对用户可见文本进行本地化。

## 使用 Docker 启动完整演示

要求：Docker Engine 24+、Docker Compose v2。

```bash
cp .env.example .env
# 以下 Docker 命令从仓库根目录运行（不是 cn/）；先填写全新的数据库密码和 JWT_SECRET。
docker compose up --build
```

打开 `http://localhost:8080/`（英文）或 `http://localhost:8080/cn/`（中文）。Docker 演示数据会创建仅供本地使用的账号：

```text
用户名：demo
密码：Demo@123456
```

将服务暴露到任何网络前，请更换全部密钥。Docker 演示仅用于评估，不应用于生产环境。

Compose 使用 MySQL 5.7.18 和独立的 `mysql57-data` 卷；原 MySQL 8 的 `mysql-data` 卷保留，不应直接挂载到 MySQL 5.7。空数据卷会执行完整 `init.sql`，再加载 `demo/sql/demo-data.sql` 中的可选本地演示数据。已有数据卷不会再次初始化，应先备份并比对当前结构，只补缺失且适用的内容；切勿删除有数据的卷来强制初始化。`cn/docker-compose.yml` 仅供独立中文版使用，双语部署请使用根目录编排。

## 中英文生产部署

数据库安装、初始管理员、TLS／私有 HTTP 绑定、可选字体挂载和显式启用验收见[运维交接](docs/OFFLINE_DEPLOYMENT.md)。数据库和实际部署步骤由运维自行执行。

生产镜像会在 `/` 提供英文正式系统，在 `/cn/` 提供中文正式系统。用户通过页面右上角切换语言时会保留当前业务页面；两套界面共用同一个 API、账号、登录状态和数据库。

```bash
cp .env.production.example .env.production
# 编辑 .env.production，填写现有数据库和正式访问地址。
docker compose --env-file .env.production -f docker-compose.production.yml up -d --build
```

生产模板把 HTTP 绑定到 `127.0.0.1:8080`，由宿主机 HTTPS 反向代理对外提供服务。配置后访问 `https://正式域名/` 或 `https://正式域名/cn/`。同一镜像还在 `/demo/` 和 `/cn/demo/` 提供静态演示。生产编排不会创建 MySQL，也不会导入 `demo-data.sql`，只会连接 `DB_URL` 指定的现有数据库。

首次启动前必须完成下方数据库初始化，已有库需单独执行适用升级。生产编排关闭管理员自动初始化，首次使用前应明确创建管理员。部署后检查公开地址的 `/api/health`；它仅检查进程存活，还应验证登录与患者页面再验收。以上双语生产命令均从仓库根目录执行。

中文 PDF 导出需要具有 TrueType（`glyf`）轮廓的中文字体。后端 Docker 镜像安装 `fonts-wqy-microhei`；非 Docker/systemd 部署在 Debian/Ubuntu 上请安装该包，并确认服务账号可读取 `/usr/share/fonts/truetype/wqy/wqy-microhei.ttc`。可用 `REPORT_PDF_FONT_PATH` 指定兼容的自定义字体。使用 CFF 轮廓的 Noto CJK 字体集合不受当前 PDFBox 渲染器支持，将被跳过。如果没有可覆盖报告中文字形的字体，导出会返回字体配置错误，不会生成不可读文本。安装后重启应用，并实际下载中文 PDF 检查正文与患者姓名；HTML 预览不能证明 PDF 字体正常。

## 技术栈

- 后端：Java 8 兼容源码／字节码（JDK 17 构建）、Spring Boot 2.5、MyBatis-Plus、MySQL 5.7.18、JWT。
- 前端：Vue 3、Vite、Vue Router、Element Plus、ECharts。
- 测试：JUnit 5、Mockito、H2 MySQL 模式、Node.js 测试运行器。
- 部署：Docker Compose、Nginx、GitHub Actions、GitHub Pages。

## 本地开发

环境要求：推荐 JDK 17（源码和字节码目标兼容 Java 8，CI/Docker 使用 17）、Maven 3.8+、Node.js 20+、MySQL 5.7.18；完整初始化及运行时工作流契约要求该版本。

<a id="database-initialization"></a>

### 1. 创建数据库

```sql
CREATE DATABASE family_health CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```bash
mysql -u root -p family_health < src/main/resources/sql/init.sql
```

新建空库只执行 [init.sql](src/main/resources/sql/init.sql)，其中包含完整系统结构、工作流守卫及必要基础数据，包括报告审核。历史增量及其他初始化版本均已合并到该文件。已有库先备份，再将实际结构与 `init.sql` 比对，按[部署说明](docs/OFFLINE_DEPLOYMENT.md#medical-review-setup)只补缺失且兼容的内容。[demo-data.sql](demo/sql/demo-data.sql) 仅用于本地演示，禁止导入生产环境。

完整初始化已包含照护计划协作结构，协作时间采用 UTC `DATETIME(6)` 并由应用显式转换。内部 `workflow_version=0` 计划仍须明确复制、发布，不自动建立行动项或通知。安装表结构不会分配护理账号、授予患者权限或启用协作功能。发布前应在隔离数据库核对实际流程并演练完整备份恢复。停用时保留已发布历史。

中英文初始化结构相同、显示文字分别本地化，一个数据库只选择一版。工作流结构契约针对 MySQL 5.7.18，使用服务校验和兼容触发器，不依赖 CHECK 执行。修改存储时应同步维护两版 `init.sql` 和运行时 `*-schema.json` 契约。初始化仅用于空库，不创建管理员账号；已有库按[运维交接](docs/OFFLINE_DEPLOYMENT.md)审查结构差异，不能用 `init.sql` 升级。MySQL DDL 会隐式提交，出错后应检查已完成步骤。

### 2. 配置环境变量

复制 `.env.example`，至少填写以下变量。Compose 会读取 `.env`，但 Maven/Spring Boot 不会自动加载此文件；本地启动前请在终端进程或 IDEA 运行配置中设置环境变量。

```dotenv
DB_URL=jdbc:mysql://127.0.0.1:3306/family_health?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC
DB_USERNAME=family_health
DB_PASSWORD=replace-with-a-strong-password
JWT_SECRET=replace-with-at-least-32-random-bytes
BOOTSTRAP_ADMIN_ENABLED=true
BOOTSTRAP_ADMIN_USERNAME=admin
BOOTSTRAP_ADMIN_PASSWORD=replace-with-a-strong-password
```

仅在显式启用时执行管理员初始化。请使用独立管理员用户名：如果同名账号已存在，初始化会给它授予管理员角色。完成初始化后关闭此功能，并修改初始密码。

### 3. 启动后端

```bash
mvn spring-boot:run
```

API 默认监听 `http://localhost:8082`，无需登录的存活检查地址为 `http://localhost:8082/api/health`。

### 4. 启动前端

```bash
cd frontend
npm ci
npm run dev
```

Vite 通常监听 `http://localhost:5174`，将 `/api` 代理到 `http://localhost:8082`。开发时可在 `frontend/.env.local` 设置 `DEV_PROXY_TARGET` 修改代理目标；生产界面固定使用 `/api`，需由 Nginx 转发。开发中文版时在 `cn/frontend` 运行相同命令并访问 `/cn/`。

## 关键配置

| 变量 | 用途 | 生产建议 |
| --- | --- | --- |
| `DB_URL` | MySQL 连接 | 启用 TLS，并使用最小权限数据库账号 |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库凭据 | 存放在密钥管理服务中 |
| `JWT_SECRET` | 令牌签名 | 至少 32 个随机字节，并有计划地轮换 |
| `JWT_EXPIRATION_MS` | 令牌有效期（毫秒） | 使用符合风险要求的较短时长 |
| `CORS_ALLOWED_ORIGINS` | 浏览器来源 | 仅填写明确的 HTTPS 来源 |
| `BOOTSTRAP_ADMIN_*` | 初始管理员 | 仅启用一次，随后关闭 |
| `OCR_API_KEY` / `OCR_BASE_URL` / `OCR_MODEL` | 可选 OCR 服务 | API 密钥仅保存在服务端 |
| `DEEPSEEK_API_KEY` / `DEEPSEEK_API_URL` / `DEEPSEEK_API_MODEL` | 可选 AI 分析 | 先审查隐私和数据保留策略 |
| `CARE_PLAN_ENABLED` | 协作照护计划开关，默认 `false` | 迁移与验收完成后，由获授权的部署决策启用 |
| `MEDICAL_REVIEW_API_ENABLED` / `MEDICAL_REVIEW_ENABLED` | 审核 API 与原生审核流程的独立开关，均默认 `false` | 需要完整审核结构；自动流程仅接受当前版本来源核验通过的资料 |
| `ALERT_WORKFLOW_ENABLED` | 独立测量随访，默认 `false` | 生产 Compose 从 `.env.production` 读取；迁移不会启用 |
| `REPORT_PDF_FONT_PATH` | 可选容器／本机 PDF 字体路径；留空使用已安装字体 | 宿主机自定义字体需只读挂载，并验收实际导出 |
| `DEV_PROXY_TARGET` | Vite 开发代理目标 | 生产不使用此值，由 Nginx 转发 `/api` |

完整配置请查看 [.env.example](.env.example) 和 [application.yml](src/main/resources/application.yml)。

基础 Hikari 配置在所有环境向 Connector/J 传入 `characterEncoding=UTF-8` 和 `characterSetResults=UTF-8`，使客户端、连接、结果三项 MySQL 字符集均为 `utf8mb4`，满足原生存储校验。自定义连接池配置及数据库 URL 的编码参数应保留这一约定。

## 通知与数据安全

平台可通过企业微信或钉钉机器人 Webhook 及浏览器通知主动发送消息。Webhook 地址和机器人密钥属于敏感信息，API 返回时会脱敏，严禁提交到版本库。

新安装只使用适用于 MySQL 5.7.18 的完整 [init.sql](src/main/resources/sql/init.sql)，每版系统 SQL 目录仅保留此文件，不能用于升级已有库。`demo/sql/demo-data.sql` 仅用于本地演示。应用启动不运行结构迁移。已有数据库应先备份、比对表列索引与权限，再按[运维交接](docs/OFFLINE_DEPLOYMENT.md)执行适用差异。

### 已有数据库升级与回退（2026-12-12）

- 新空库直接运行本版 `init.sql`。已有数据库请先备份并停止写入，在维护窗口按[成员姓名约束升级脚本](../deploy/migrations/20261212-patient-name.sql)逐步执行。确认 `patient` 的唯一索引包含 `user_id, name, active_name_guard` 且 `invalid_rows` 为 0，再启用新版应用。该变更需要重建表，保留已删除档案的原名。
- 回退前停写并按[回退脚本](../deploy/migrations/20261212-patient-name.rollback.sql)检查 `duplicate_groups`。仅当结果为 0 才能恢复旧索引。若存在同名历史档案，保留新结构和新应用，避免丢失数据。
- 普通服药提醒以计划时间或稍后提醒时间为准，超过 60 分钟只记为漏服。通知结果不明时不自动重发。容器默认时区为 `Asia/Shanghai`，如需修改，请统一配置 API 与数据库的 `TZ`。
- 家庭备份可以只导出当前成员。ZIP 上限 100 MiB，解压后的 JSON 上限 200 MiB。问诊摘要不参与恢复。超限时应按成员导出，单个成员仍超限时需使用完整数据库和附件备份。

中文后端镜像使用仓库根目录作为构建上下文，供测试核对两版 SQL。从本目录执行 `docker compose build api` 时已自动使用该上下文。根目录 All-in-One 空卷默认加载英文版系统初始化脚本。若使用自备完整 SQL，在启动前通过 `ALLINONE_INIT_SQL` 指定文件路径。旧版自备库也需要比对并升级上述成员约束。已有数据卷不会重新初始化。

## 构建

专病定义及角色菜单已包含在 `init.sql`。应用启动不会自动修改数据库结构；现有患者不会自动获得透析专病角色，需在患者编辑页选择“透析患者”。

```bash
mvn clean package
cd frontend
npm run build
cd ../
```

也可使用 [Makefile](Makefile) 执行 `make build`。

## 生产检查

- 轮换数据库、JWT、AI、Webhook 和初始管理员凭据。
- 首次初始化后关闭初始管理员创建功能。
- 启用 HTTPS、精确 CORS 来源、安全反向代理头和请求大小限制。
- 制定 MySQL 备份策略并定期验证恢复流程。
- 应用内家庭记录备份不是全平台灾备：仅覆盖预览列出的记录类型，不包含问诊聊天、照护全流程和医生工作台记录、协作计划/版本/行动项/回执/事件/证据、护理分配、命令与通知历史、授权及系统账号；附件仅包含数据库内嵌内容。恢复创建独立副本，并关闭用药提醒与自动分析；通知渠道和照护成员需重新配置。数据库与附件存储仍需单独备份。
- 大型附件应存放在带访问控制、恶意软件扫描和生命周期策略的对象存储中。
- 上线前审查 [安全策略](SECURITY.md)、[开源发布检查表](docs/OPEN_SOURCE_RELEASE_CHECKLIST.md) 和 [产品评审](docs/PRODUCT_REVIEW.md)。
- Java 8 / Spring Boot 2.5 基线以兼容性为主；长期生产部署前应升级到受支持的运行时和框架。

## 项目结构

```text
├── deploy/                         # 后端镜像和 Nginx 示例
├── demo/                           # 独立静态交互演示
├── docs/                           # 用户、部署和产品文档
├── frontend/                       # Vue 3 Web 应用
├── src/main/java/                  # Spring Boot API
├── src/main/resources/sql/
│   └── init.sql                    # 唯一完整系统初始化，仅用于空库
├── .env.example                    # 不含真实密钥的配置模板
├── .env.production.example         # 连接现有数据库的生产配置模板
├── docker-compose.production.yml   # 中英文生产部署
└── docker-compose.yml              # 本地全栈演示
```

## 许可证

本项目采用 [MIT 许可证](LICENSE) 发布。
