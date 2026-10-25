# Full UI Refresh Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Refactor every existing page into the selected polished care-oriented visual system in both editions.
**Architecture:** Shared page-heading component and existing semantic theme tokens; migrate page headers/layouts in three disjoint file batches while retaining business scripts and guards. Root integrates shell, selectors, coverage and verification.
**Tech Stack:** Vue 3, Vite, Element Plus, existing Node tests.
**Spec:** docs/superpowers/specs/2026-10-25-full-ui-refresh-design.md

## Global Constraints
- No backend, API contract, database, clinical rules, authentication or authorization changes.
- Preserve routes, query/deep links, role/capability guards, unsaved-change protection, patient/account invalidation, event bindings and source-specific workflow meanings.
- No real patient data in testing fixtures or screenshots; no production mutations during UI testing.
- No framework replacement or new runtime dependencies. Use Vue 3, Vite, Element Plus and existing assets.
- Both language editions ship equivalent layout and interactions, with localized copy.
- Preserve appearance/branding/senior/reduced-motion/print behavior.

## Review Focus
- Narrow screens and long bilingual labels must not cover actions or patient identity.
- Restricted/deep-linked care views must not mount unrelated data-fetching components.
- Dialog/selector bindings must retain disabled/loading/destructive-confirmation behavior.
- Color and status meanings must remain distinguishable in every appearance mode.
- All 33 views and nested dialogs must be covered, not only the family homepage.

### Task 1: Shared visual system and public surfaces
**Owner:** theme agent
**Files:** both editions of src/styles/*.css, src/views/Login.vue; demo/styles.css and cn/demo/styles.css (discover actual stylesheet filenames before editing).
**Consumes:** Existing --care-*, --ink-*, --app-* and Element Plus tokens.
**Produces:** Consistent page/surface/navigation/form/table styles with known selectors intact.
- [x] Audit current cascade and replace conflicting defaults/gradients in their existing owning files.
- [x] Apply light default palette, spacing and typography; preserve alternative modes and state colors.
- [x] Refine module layout, tab bars, tables, dialogs and mobile breakpoints. Keep sticky offsets and guide reservations working.
- [x] Refresh login and both static demo visual styles with no auth/demo behavior change.
- [x] Compile changed styles and report scope, validation and remaining concerns.

### Task 2: Care and role workspaces
**Owner:** care agent
**Files:** both editions of CareCenter.vue, DoctorWorkspace.vue, NurseWorkspace.vue, ClinicalWorkbench.vue, CareJourneyManager.vue, HealthAnalysisManager.vue, MonitoringCenter.vue, FamilyHealthManager.vue, Dashboard.vue, CareExecutionReportView.vue, AlertWorkflowDetailRoute.vue, CarePlanDetailRoute.vue.
**Consumes:** WorkspacePageHeader.vue and existing semantic tokens.
**Produces:** Purposeful headers, action hierarchy and responsive care/workspace layouts.
- [x] Inspect each view and its embedded workflow before touching markup.
- [x] Adopt the shared heading where appropriate (custom role/clinical headers may retain equivalent structure).
- [x] Reduce decorative nesting; organize overview, actions and details clearly. Keep all patient/permission/workflow guards.
- [x] CareCenter: emphasize patient context and daily tasks, make record actions understandable; low-frequency settings should not dominate.
- [x] Keep mobile and English/Chinese behavior equivalent.
- [x] Compile every owned SFC and report per-page coverage.

### Task 3: Records, specialist and administration pages
**Owner:** data agent
**Files:** both editions of AlertManager.vue, AuditLogManager.vue, BpPatternManager.vue, BpSelfMonitorManager.vue, ComplicationTrackingManager.vue, DataExportManager.vue, DialysisManager.vue, DryWeightManager.vue, HealthAutomationManager.vue, HealthReportManager.vue, MedicalRecordManager.vue, MedicationManager.vue, MenuManager.vue, NotificationSettings.vue, NutritionAssessmentManager.vue, NutritionDiaryManager.vue, PatientManager.vue, PlatformBrandingManager.vue, RoleManager.vue, UserManager.vue; view-owned dialysis-manager.css.
**Consumes:** WorkspacePageHeader.vue and existing semantic tokens.
**Produces:** Consistent headings, toolbars, record/list/detail layouts and dialogs.
- [x] Inventory all owned pages including embedded subviews.
- [x] Replace bulky duplicate header markup with shared heading while retaining actions and conditionals.
- [x] Improve toolbar grouping, table readability, form hierarchy and narrow-screen behavior.
- [x] Keep original handlers, form refs, validation, permission/disabled states and patient selection semantics.
- [x] Compile every owned SFC and report per-page coverage.

### Task 4: Shell and integration
**Owner:** root
**Files:** both editions of App.vue; components/WorkspacePageHeader.vue, WorkspaceNav.vue, PatientSwitcher.vue, PatientSelect.vue; relevant tests; verification notes.
**Interfaces:** WorkspacePageHeader accepts title, description, eyebrow, titleId, headingLevel (default 1); title and actions slots; root class workspace-page-heading. It performs no data access and emits no business events.
- [x] Create shared heading contract before parallel page edits.
- [x] Refine light shell, mobile controls, account/search surfaces and patient selector hierarchy.
- [x] Preserve public routes, permissions, patient notice behavior and navigation guards.
- [x] Install locked dependencies in worktree, record baseline suites.
- [x] Run complete frontend suites/builds for both editions; diagnose any failures against baseline.
- [x] Build an exhaustive 33-page coverage matrix and compile every view.
- [x] Use a local synthetic-data harness to check actual Vue rendering; keep harness isolated from production builds.
- [x] Run independent diff review, address actionable findings, commit coherent result and present actual application preview.
