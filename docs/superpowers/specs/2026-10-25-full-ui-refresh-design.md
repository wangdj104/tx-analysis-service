# 澄心健康全站 UI 重构
Date: 2026-10-25

## Intent and authorization
The user selected a polished, light, personal-care visual direction in the interactive preview and then explicitly expanded implementation to "全部页面 全部重构". Implement the real Vue application in both languages, not another standalone prototype. The existing main checkout is clean; base commit is ddc3c72da8fb3f8ff1ea0bf956cd6be117f0c40d. Work on codex/full-ui-refresh in the existing managed worktree.

## Selected approach
Use the existing Vue 3 / Element Plus application and incrementally replace inconsistent visual structures across all pages in one coherent branch. A colors-only overlay would leave navigation and page hierarchy inconsistent; a new frontend framework would add migration risk without helping the requested appearance. The user chose the visual direction already and expanded its scope to the entire application.

## Visual system
- Warm near-white page background, white navigation and surfaces, restrained forest/sage green accents.
- Stable patient identity in the shell and patient-specific entry surfaces. Clear heading, useful supporting text, one primary action per section where applicable.
- Use typography, spacing and region roles to create hierarchy, not repeated decorative gradients or nested bordered cards.
- Body text 14px or greater where practical; mobile essential task titles 16px and supporting text 13px or greater. Compact metadata may remain 12px. Visible focus and touch targets at least 44px for primary interactions.
- Consolidate existing global styling responsibilities rather than adding an unrestricted last-wins override sheet.
- Keep existing appearance choices (including dark/high-contrast modes), branding, senior mode, reduced motion and print/report styles working.

## Complete scope
All 33 Vue views in frontend/src/views and cn/frontend/src/views, including routed pages and embedded legacy subviews. Shell, navigation, patient selector, search, account/password dialogs and onboarding surface must match. Nested business panels inherit the unified styles; fix obvious local hard-coded layout clashes. English and Chinese static demos receive compatible styling. Existing data/loading/empty/error/permission-denied states remain real, not replaced by synthetic content.

## Constraints
1. No backend, API contract, database, clinical rules, authentication or authorization changes.
2. Preserve routes, query/deep links, role/capability guards, unsaved-change protection, patient/account invalidation, event bindings and source-specific workflow meanings.
3. No real patient data in testing fixtures or screenshots; no production mutations during UI testing.
4. No framework replacement or new runtime dependencies. Use Vue 3, Vite, Element Plus and existing assets.
5. Both language editions ship equivalent layout and interactions, with localized copy.
6. Production deployment is a separate release step after the branch is built, reviewed and ready; the earlier startup deployment is not reused as evidence for this UI.
7. All page coverage is recorded explicitly. Do not claim full browser verification for pages only compiled or statically inspected.

## Completion evidence
- Existing frontend suites and production builds in both editions.
- Vue template/script/style compilation across all views and changed components.
- Browser checks at desktop and narrow widths for representative role dashboards, tables/forms, login, patient context, dialogs, long text, empty/error states and appearance modes.
- Meaningful regression tests for new navigation/search/record selection behavior where introduced; do not add tests that only mirror visual declarations.
- A fresh independent review of the complete diff.
