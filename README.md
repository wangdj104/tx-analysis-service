# Chengxin Health

**English** · [简体中文](cn/README.md) · [Live demo](https://wangdj104.github.io/tx-analysis-service/) · [中文演示](https://wangdj104.github.io/tx-analysis-service/cn/)

Chengxin Health is an open-source continuous-care platform that connects clinicians, patients, and families around one longitudinal health record. It combines clinical review, care plans, daily measurements, medication adherence, medical records, dialysis, nutrition, alerts, and family coordination without confusing decision support with medical diagnosis.

[![Backend CI](https://img.shields.io/badge/backend-Spring%20Boot-6DB33F)](pom.xml)
[![Frontend CI](https://img.shields.io/badge/frontend-Vue%203-42B883)](frontend/package.json)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

> This project helps people record and organize health information. It does not diagnose conditions or replace professional medical advice.

## Why Chengxin Health

Health management often breaks down between visits: measurements live in one place, medication plans in another, family updates in chat messages, and clinical decisions in disconnected records. Chengxin Health turns those fragments into a shared, permission-aware care journey.

- **For clinicians:** reduce repetitive collection work, surface exceptions first, review imported or AI-assisted content before it reaches patients, and keep follow-up work measurable.
- **For patients:** understand today's plan, record health data with less friction, keep appointments and instructions together, and retain a portable longitudinal record.
- **For families and caregivers:** coordinate medication, measurements, appointments, and handovers without losing accountability or exposing unrelated private information.
- **For healthcare organizations:** standardize continuous-care workflows, improve follow-up completion and data quality, preserve an audit trail, and apply the organization's own brand without rebuilding the product.

The platform is designed around **human-in-the-loop healthcare**. Automation creates reminders, detects threshold breaches, assembles trends, and prepares review queues; clinicians remain responsible for diagnosis, treatment decisions, prescriptions, and approval of AI-assisted output.

## One platform, role-specific experiences

| Role | Primary workspace | Typical outcomes |
| --- | --- | --- |
| Doctor | Assigned patients, risk queue, clinical review, care plans, schedules, reports | Spend attention on exceptions, document decisions, and coordinate follow-up |
| Patient | Daily plan, measurements, medication check-ins, visits, consultation, records | Know what to do next and keep a continuous personal health history |
| Family / caregiver | Shared tasks, delegated recording, reminders, handovers, emergency card | Support care safely with explicit access boundaries |
| Nurse | Assigned and explicitly authorized plan follow-up | Record assisted execution and help; route clinical review to doctors |
| Administrator | Accounts, roles, menus, branding, notification channels, audit logs | Operate a configurable, traceable platform across teams |

## Product capabilities

- Role-specific workspaces, menus, and data scopes for doctors, patients, family caregivers, and administrators.
- Doctor workspace with assigned-patient scope, priority alerts, clinical notes, care plans, and human review of imported records and AI-assisted analysis.
- Family-care workspace with patient switching, daily tasks, handovers, shared caregivers, symptom tracking, and visit questions.
- Medication catalog, prescription history, reminders, dose check-ins, inventory, restocking, and low-stock warnings.
- Blood-pressure and glucose tracking, personal targets, health timeline, and CSV export.
- Medical-record upload, attachments, optional OCR, structured results, abnormal-result review, and trend charts.
- Dialysis records, schedules, dry-weight management, text import, statistics, and AI-assisted analysis.
- Nutrition diary and assessment, complication tracking, alert rules, reports, and scheduled analysis.
- WeCom/DingTalk webhook notifications, browser notifications, delivery channels, and audit logs.
- Account, role, menu, permission, privacy-masking, backup, and restore controls.

## End-to-end care scenarios

- **Daily chronic-care management:** blood pressure, glucose, oxygen saturation, weight and heart-rate entry; threshold alerts; trend review; medication lists; adherence check-ins; missed-dose escalation; recurring follow-up tasks.
- **Appointments and follow-up:** clinician availability, booking, rescheduling and cancellation; shared schedules; post-visit summaries; prescription records; recurring follow-up reminders; visit timeline.
- **Remote consultation:** three-party text consultation with near-real-time message refresh, voice/video WebRTC sessions, structured symptom intake, record attachments, archived transcripts and specialty recommendations.
- **Hospital and recovery:** treatment plans, procedure and medication schedules, rehabilitation check-ins, wound and drainage observations, discharge instructions and abnormal-symptom escalation.
- **Home care and emergency readiness:** multiple caregivers with graded permissions, shift handovers, care logs, medication inventory, emergency calls and an offline-readable critical medical card.
- **Special populations:** child growth observations, vaccination plans, maternity timelines, multiple guardians, mental-health questionnaires and private visibility controls.
- **Governance and operations:** patient-controlled sharing, multi-clinician authorization, masked exports, operation audit, clinician scheduling, patient grouping and completion/adherence/target-rate reporting.

## Collaborative care plans

The application implements a doctor → patient/family → nursing follow-up → doctor review workflow, with private drafts, published versions, one-time actions, assisted-entry receipts, help requests and retained history. Nursing is a separate role with a [restricted follow-up queue](docs/USER_GUIDE.md#44-collaborative-doctor-plan-tasks); it requires both an active patient assignment and an explicit `CARE_PLAN` grant. Family membership alone does not grant plan access, and administrators do not gain clinical authority from their role.

`CARE_PLAN_ENABLED` defaults to `false`. Installing the additive migration does not activate the workflow. Implementation and local regression results are recorded separately from final real MySQL/browser acceptance, public-demo verification and deployment in the [release evidence](docs/CARE_PLAN_COLLABORATION_RELEASE.md) and [machine-readable evidence](docs/verification/care-plan-collaboration.json). Final runtime `af06584b655b875ebfd16d0482a9712a99dc6cec` passed both real MySQL gates, all ten browser scenarios per language and all seven CI jobs, including backup contracts and bilingual logo/default-save corrections. The selected final role recordings/screenshots are verified. The evidence-only docs commit is identified by Git history and must preserve the tested runtime identity; the backend has not been deployed or activated in production. Provider delivery and clinical effectiveness have not been validated.

## Care execution and visit preparation

The read-only report separates a fresh current-action snapshot from activity recorded during a selected period (30 local calendar dates by default). Record owners, authorized family caregivers, assigned doctors and separately authorized nurses can prepare EN or zh-CN HTML/PDF, current-actions CSV and period-events CSV. Counts, original notes, assisted-entry identity and review waiting remain explicit; the report does not calculate clinical effectiveness or a completion rate.

`CARE_PLAN_ENABLED` remains default `false`; this backend has not been deployed or activated in production. The reviewed candidate passed CI/native/browser gates. The test-only settled-dialog capture correction is reviewed and published. Final same-source software/export and bounded visual/media acceptance passed after one disclosed CN job rerun; the evidence-only documentation publication is separate. See the [report guide](docs/USER_GUIDE.md#45-care-execution-and-visit-preparation), [report release evidence](docs/CARE_EXECUTION_REPORT_RELEASE.md) and [machine-readable evidence](docs/verification/care-execution-report.json) for verified layers and limits. The existing public static demo remains the earlier fictional showcase; no execution-report simulator was added.

## Measurement abnormality follow-up (Phase A)

Implemented behind independent `ALERT_WORKFLOW_ENABLED=false`: measurement → named acceptance → handling evidence → self/assisted feedback → reasoned personal or doctor-only clinical closure. Both native measurement paths and existing role pages are connected; correction/revocation/uncertain-result paths retain traceable history. Nurse assignment still requires explicit `MEASUREMENTS` access and grants no `CARE_PLAN` or clinical closure authority.

The [release checkpoint](docs/ALERT_WORKFLOW_RELEASE.md) and [verification record](docs/verification/alert-workflow.json) separate real-service/H2 and real-Vue/fake-API checks from **NOT_RUN** native MySQL 5.7.18, actual Java 8, browser/live HTTP, restore and provider gates. Fresh root/CN backend389 each, Node106/98 and both builds passed at sealed source922eaac. The consolidated whole-branch fixes await independent scoped re-review; no rollout or whole-roadmap completion is claimed. The UI preserves original readings/units but withholds normalized numeric comparison/thresholds pending an authoritative comparison-unit contract. The current production Compose template forwards `ALERT_WORKFLOW_ENABLED` from `.env.production`, defaulting to `false`. See the [operator handoff](docs/OFFLINE_DEPLOYMENT.md).

## Connected timeline, specialty follow-up and recovery

The family health timeline now combines authorized measurements, abnormality follow-up, published care-plan events, medication facts, inventory movements, family coordination and emergency requests. Each fact retains its source and current handling state, with navigation back to the original module. Delivery receipts never mark care as executed. The view reads up to 200 current authorized facts per selected date range.

Rehabilitation, nutrition, dialysis, child/maternity and mental-health pages use the existing collaborative plan workflow for execution, help or missed work, manual revision and stage review. Report source verification and doctor review remain separate; current assigned-doctor authority is required for clinical decisions.

The shared request boundary discards superseded account, patient and permission responses. Family imports disable historical reminders and preserve their limited coverage; a separate full database/attachment rehearsal verifies an isolated copy and prevents the restored application from starting with old grants or queued notifications. See the [isolated recovery procedure](docs/OFFLINE_DEPLOYMENT.md#isolated-restore).

## Product principles

1. **One longitudinal record:** measurements, treatment events, consultations and documents remain connected to the patient timeline.
2. **Exception-first workflows:** dashboards prioritize overdue work, abnormal readings, incomplete records and review-required AI output.
3. **Explicit consent and least privilege:** role permissions and patient-level grants are separate, visible and revocable.
4. **Automation with confirmation:** safe administrative steps can run automatically; clinically meaningful changes retain a human approval point.
5. **Traceability:** sensitive reads and writes, review decisions and notification delivery are auditable.
6. **Deployable branding:** logo, platform name, organization name, ownership text and page background can be configured without a source-code fork.

## Try the static demo

The repository includes a backend-free, bilingual product tour with fictional data:

- **English:** [open the live demo](https://wangdj104.github.io/tx-analysis-service/) · [source](demo/index.html)
- **中文:** [打开中文演示](https://wangdj104.github.io/tx-analysis-service/cn/) · [source](cn/demo/index.html)
- Local preview: serve the `demo` directory with any static HTTP server.
- GitHub Pages deploys both languages from `main` through the included [workflow](.github/workflows/demo-pages.yml).

Switch among doctor, patient, family, nurse, and administrator roles to explore simulated examples of 40 workflows across chronic-disease monitoring, appointments, remote consultation, recovery, home care, emergency information, child and maternity care, mental health, privacy, and operations. Actions update tab-local demo state and audit events; no network request or real clinical processing occurs. Demo coverage is not evidence that every production workflow has been verified; see the [functional audit and verification boundaries](docs/FUNCTIONAL_AUDIT_20260922.md).

## Language layout

The repository root is the English edition. The complete Chinese edition lives in [`cn/`](cn/), including backend, frontend, SQL, documentation, and demo files. When adding a feature, update both editions in the same pull request; shared protocol fields, permission keys, table names, and API paths should remain identical while user-facing text is localized.

## Full local demo with Docker

Requirements: Docker Engine 24+ and Docker Compose v2.

```bash
cp .env.example .env
# Set fresh MYSQL_PASSWORD, MYSQL_ROOT_PASSWORD and JWT_SECRET values in .env.
docker compose up --build
```

Open `http://localhost:8080/` (English) or `http://localhost:8080/cn/` (Chinese). The Docker demo data creates this local-only account:

```text
Username: demo
Password: Demo@123456
```

Change all secrets before exposing a deployment to any network. The Docker demo is intended for evaluation, not production.

Compose uses MySQL 5.7.18 and the separate `mysql57-data` volume. It leaves the former MySQL 8 `mysql-data` volume untouched; do not attach that volume to MySQL 5.7. On an empty volume, Compose runs the complete `init.sql`, then optional local data from `demo/sql/demo-data.sql`. Existing volumes are not reinitialized. Compare an existing database against the current schema and apply only reviewed missing changes after a backup; do not delete a volume containing records to force initialization.

## Bilingual production deployment

Follow the [operator handoff](docs/OFFLINE_DEPLOYMENT.md) for database setup, the first administrator, TLS/private HTTP binding, optional font mounting and opt-in acceptance. Database changes and actual deployment are operator-run.

The production image serves the English application at `/`, the Chinese application at `/cn/`, and preserves the current route when the language control in the top-right corner is used. Both applications use the same API, accounts, sessions, and database.

```bash
cp .env.production.example .env.production
# Edit .env.production with the existing database and public origin.
docker compose --env-file .env.production -f docker-compose.production.yml up -d --build
```

The production template keeps HTTP on `127.0.0.1:8080` behind your host HTTPS reverse proxy. Open `https://your-domain/` or `https://your-domain/cn/` after configuring it. The same image also exposes the standalone demonstrations at `/demo/` and `/cn/demo/`. This production compose file does not create MySQL and does not import `demo-data.sql`; it connects to the existing database configured by `DB_URL`.

Run the database scripts below before first startup; upgrades for an existing database must be applied separately. Production Compose keeps administrator bootstrap disabled, so provision an administrator deliberately before first use. Check `/api/health` through the public origin after startup; it is a liveness check, so also verify sign-in and a patient page before accepting the release.

Chinese PDF downloads require a CJK font with TrueType (`glyf`) outlines. The backend Docker images install `fonts-wqy-microhei`. For non-Docker/systemd deployments on Debian or Ubuntu, install that package and verify `/usr/share/fonts/truetype/wqy/wqy-microhei.ttc` is readable by the service account. A custom compatible font can be selected with `REPORT_PDF_FONT_PATH`. Noto CJK collections with CFF outlines are not supported by this PDFBox renderer and are skipped. If no usable font covers the Chinese report text, export reports a setup error rather than generating unreadable text. Restart after installing the font and download a Chinese PDF, including patient names; HTML previews do not verify PDF support.

## Technology stack

- Backend: Java 8-compatible source/bytecode (JDK 17 build), Spring Boot 2.5, MyBatis-Plus, MySQL 5.7.18, JWT.
- Frontend: Vue 3, Vite, Vue Router, Element Plus, ECharts.
- Testing: JUnit 5, Mockito, H2 MySQL mode, Node test runner.
- Deployment: Docker Compose, Nginx, GitHub Actions, GitHub Pages for the static demo.

## Local development

### Requirements

- JDK 17 recommended (source/bytecode target remains Java 8; CI and Docker use 17)
- Maven 3.8+
- Node.js 20+
- MySQL 5.7.18; the complete initializer and runtime workflow contracts require this version

<a id="database-initialization"></a>

### 1. Create the database

```sql
CREATE DATABASE family_health CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```bash
mysql -u root -p family_health < src/main/resources/sql/init.sql
```

Use [init.sql](src/main/resources/sql/init.sql) as the sole initializer for a new empty database. It includes all system schemas, workflow guards and required seed data, including report review. Historical upgrade and alternative initialization scripts have been consolidated into this file. For an existing installation, back up first, compare its actual schema with `init.sql`, and apply only the missing compatible changes as described in the [setup guide](docs/OFFLINE_DEPLOYMENT.md#medical-review-setup). [demo-data.sql](demo/sql/demo-data.sql) is optional local demo data and must not enter production.

Patient specialty definitions and role/menu seeds are included in `init.sql`. Application startup no longer runs a schema migration. Existing patients are not assigned a specialty automatically; assign the dialysis specialty in the patient editor to enable its navigation.

The complete initialization includes collaborative care plans with UTC `DATETIME(6)` timestamps. Internal `workflow_version=0` plans remain internal until explicitly copied and published. Installing schema does not assign nurses, grant patient access or enable the collaboration feature. Before release, verify the deployed workflow and a complete backup/restore drill on an isolated database. Retain published history when disabling this subsystem.

Both editions share the same schema with localized seed labels; choose one edition per database. The workflow contracts target MySQL 5.7.18 and use service validation and compatible triggers without relying on CHECK enforcement. Keep both editions' `init.sql` and the runtime `*-schema.json` contracts in sync when changing storage. The initialization script is for an empty database only and creates no administrator account. Existing installations require a reviewed schema comparison as described in the [operator handoff](docs/OFFLINE_DEPLOYMENT.md). MySQL DDL commits implicitly; inspect completed steps after an error.

### 2. Configure environment variables

Copy `.env.example` and set at least the following. Compose reads `.env`, but Maven/Spring Boot does not automatically load it: set these values in your shell or IDE run configuration before starting the backend.

```dotenv
DB_URL=jdbc:mysql://127.0.0.1:3306/family_health?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC
DB_USERNAME=family_health
DB_PASSWORD=replace-with-a-strong-password
JWT_SECRET=replace-with-at-least-32-random-bytes
BOOTSTRAP_ADMIN_ENABLED=true
BOOTSTRAP_ADMIN_USERNAME=admin
BOOTSTRAP_ADMIN_PASSWORD=replace-with-a-strong-password
```

Bootstrap runs only when explicitly enabled. Use a dedicated administrator username: if that username already exists, bootstrap grants it the administrator role. Disable bootstrap after setup and change the initial password immediately.

### 3. Start the backend

```bash
mvn spring-boot:run
```

The API listens on `http://localhost:8082` by default; its anonymous liveness endpoint is `http://localhost:8082/api/health`.

### 4. Start the frontend

```bash
cd frontend
npm ci
npm run dev
```

Vite normally serves `http://localhost:5174` and proxies `/api` to `http://localhost:8082`. Set `DEV_PROXY_TARGET` in `frontend/.env.local` to change the development proxy. The frontend uses the fixed `/api` prefix; production Nginx must proxy that prefix to the backend. For the Chinese development frontend, run the same commands in `cn/frontend` and open `/cn/`.

## Key configuration

| Variable | Purpose | Production guidance |
| --- | --- | --- |
| `DB_URL` | MySQL connection | Use TLS and a least-privilege database user |
| `DB_USERNAME` / `DB_PASSWORD` | Database credentials | Store in a secret manager |
| `JWT_SECRET` | Token signature | At least 32 random bytes; rotate deliberately |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds | Use a short, risk-appropriate duration |
| `CORS_ALLOWED_ORIGINS` | Browser origins | List exact HTTPS origins |
| `BOOTSTRAP_ADMIN_*` | First administrator | Enable once, then disable |
| `OCR_API_KEY` / `OCR_BASE_URL` / `OCR_MODEL` | Optional OCR provider | Keep API keys server-side |
| `DEEPSEEK_API_KEY` / `DEEPSEEK_API_URL` / `DEEPSEEK_API_MODEL` | Optional AI analysis | Review privacy and retention policies first |
| `CARE_PLAN_ENABLED` | Opt-in collaborative care plans; defaults to `false` | Activate only after migration, acceptance and an authorized deployment decision |
| `MEDICAL_REVIEW_API_ENABLED` / `MEDICAL_REVIEW_ENABLED` | Separate review API and native lifecycle switches; both default to `false` | Requires the complete review schema and current-version source verification |
| `ALERT_WORKFLOW_ENABLED` | Independent measurement follow-up; defaults to `false` | Production Compose reads it from `.env.production`; migration never activates it |
| `REPORT_PDF_FONT_PATH` | Optional container/local PDF font path; empty uses installed fonts | Custom host fonts require a read-only container mount and export verification |
| `DEV_PROXY_TARGET` | Vite development API upstream | Not used by production; production proxies `/api` |

See [.env.example](.env.example) and [application.yml](src/main/resources/application.yml) for the complete list.

The base Hikari configuration passes `characterEncoding=UTF-8` and `characterSetResults=UTF-8` to Connector/J in every profile. This keeps MySQL client, connection and result charsets at `utf8mb4`, as required by the native storage checks. Custom connection/pool overrides must retain that contract; a database URL's encoding settings must not contradict it.

## Notifications

The platform can send proactive notifications through configured WeCom or DingTalk bot webhooks and browser notifications. A public IP is not required for outbound webhook delivery; the server only needs outbound HTTPS access.

Receiving and processing inbound WeCom messages is a separate integration. It requires a WeCom custom application or a supported long-connection bot, signature verification, replay protection, permission scoping, and message-processing rules. A callback-based deployment normally needs a public HTTPS endpoint; a supported long-connection mode can avoid that requirement.

Webhook URLs and bot secrets are sensitive. They are masked in API responses and must never be committed to source control.

## Database policy

- New installations use the complete [init.sql](src/main/resources/sql/init.sql) for MySQL 5.7.18. It is the only system initialization SQL file in each edition and must not be used as an upgrade for an existing database.
- [demo/sql/demo-data.sql](demo/sql/demo-data.sql) is optional local demo data and must never be used in production.
- Application startup does not run schema migrations. Apply reviewed database changes separately; see the [operator handoff](docs/OFFLINE_DEPLOYMENT.md).
- `init.sql` is not an upgrade or reset tool for a populated database. Back up data before any manual database operation.
- Alert workflow storage and guards are included in `init.sql`. Existing databases require a schema comparison before applying missing changes; do not use fresh init as an upgrade or assume DDL is atomic.

### Existing databases and rollback (2026-12-12)

- For a new empty database, use the edition’s `init.sql`. For an existing installation, back up the database and pause writes during a maintenance window. Follow the [patient name migration](deploy/migrations/20261212-patient-name.sql) step by step. This rebuilds `patient` and retains historical names. Start the new application only after the unique index covers `user_id, name, active_name_guard` and `invalid_rows` is zero.
- Before rolling back, pause writes and check `duplicate_groups` in the [rollback script](deploy/migrations/20261212-patient-name.rollback.sql). Restore the old constraint only at zero. If names have been reused, keep the new schema and application until the conflicting histories are reviewed.
- Personal medication reminders use the scheduled or snoozed time. After 60 minutes, a pending dose is marked missed without a late notification. Unconfirmed sends are not retried automatically. Containers default to `Asia/Shanghai`. Keep the API and database `TZ` settings aligned.
- Family archives can be exported per member. The ZIP limit is 100 MiB and the expanded JSON limit is 200 MiB. Consultation summaries are excluded. If one member alone exceeds these limits, use a full database and attachment backup.

Both backend Dockerfiles expect the repository root as the build context for cross-edition tests. The supplied Compose files select it automatically. For `docker-compose.allinone.yml`, empty volumes use the tracked English initializer by default. Set `ALLINONE_INIT_SQL` to an existing complete SQL file for a custom installation. Check older custom schemas against the migration above. Existing volumes are never reinitialized.

## Build

```bash
mvn clean package
cd frontend
npm run build
cd ../
```

Convenience commands are also available through the [Makefile](Makefile):

```bash
make build
```

## Production checklist

- Rotate all database, JWT, AI, webhook, and bootstrap credentials.
- Disable bootstrap administrator creation after initial setup.
- Use HTTPS, exact CORS origins, secure reverse-proxy headers, and request-size limits.
- Use a managed MySQL backup policy and test restore procedures.
- The in-app family archive is a scoped export, not disaster recovery: it covers the record types listed in its preview, excludes consultations/chat, care-journey and doctor-workspace records, collaboration plans/revisions/actions/receipts/events/evidence, nurse assignments, command and notification history, access grants and system accounts, and includes only database-embedded attachments. Restore creates independent copies with medication reminders and automated analysis disabled; notification channels and caregivers must be configured again. Back up the database and attachment storage separately.
- Store large attachments in access-controlled object storage with malware scanning and lifecycle rules.
- Review the [security policy](SECURITY.md), [release checklist](docs/OPEN_SOURCE_RELEASE_CHECKLIST.md), and [product review](docs/PRODUCT_REVIEW.md).
- This Java 8 / Spring Boot 2.5 baseline favors compatibility. Upgrade to a supported runtime and framework before a long-lived public production deployment.

## Documentation

- [Platform User Guide](docs/USER_GUIDE.md)
- [Measurement Follow-up Release Checkpoint](docs/ALERT_WORKFLOW_RELEASE.md)
- [Family Care Guide](docs/family-care-guide.md)
- [Everyday Health Workflows](docs/family-health-workflows.md)
- [Open-source Release Checklist](docs/OPEN_SOURCE_RELEASE_CHECKLIST.md)
- [Product Review](docs/PRODUCT_REVIEW.md)

## Project structure

```text
├── deploy/                         # Backend image and Nginx examples
├── demo/                           # Standalone interactive static demo
├── docs/                           # User, deployment, and product documentation
├── frontend/                       # Vue 3 web application
├── src/main/java/                  # Spring Boot API
├── src/main/resources/sql/
│   └── init.sql                    # Sole complete system initializer for an empty database
├── .env.example                    # Configuration template without real secrets
├── .env.production.example         # Existing-database production template
├── docker-compose.production.yml   # Bilingual production deployment
└── docker-compose.yml              # Local full-stack demo
```

## License

Released under the [MIT License](LICENSE).
