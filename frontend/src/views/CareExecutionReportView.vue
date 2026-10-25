<template><main class="execution-report-page">
  <WorkspacePageHeader title="Care execution report" description="Review recorded care by patient or plan and prepare for the next visit." eyebrow="REVIEW & PREPARE"><template #actions><router-link class="report-return" to="/care">Return to care</router-link></template></WorkspacePageHeader>
  <ExecutionReportPanel v-if="scope" :key="`${scope.patientId}:${scope.planId}`" :patient-id="scope.patientId" :plan-id="scope.planId"/><p v-else role="alert">Invalid report scope. Open the report from an authorized patient or plan.</p></main></template>
<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { parseReportRoute } from '@/utils/workspaceAccess'
import ExecutionReportPanel from '@/components/care-plan/ExecutionReportPanel.vue'
const route = useRoute(), scope = computed(() => parseReportRoute(route.fullPath))
</script>
<style scoped>
.execution-report-page { box-sizing: border-box; max-width: 1200px; margin: auto; padding: 28px 32px; min-width: 0; }
.execution-report-page > :deep(.execution-report) { padding: 22px; border: 1px solid var(--line); border-radius: 16px; background: var(--paper); }
.report-return { display: inline-flex; align-items: center; min-height: 44px; padding: 8px 14px; color: var(--care-700); border: 1px solid var(--line-strong); border-radius: 8px; text-decoration: none; }
.report-return:focus-visible { outline: 3px solid var(--care-600); outline-offset: 3px; }
@media(max-width:600px) { .execution-report-page { padding: 18px 14px; } .execution-report-page > :deep(.execution-report) { padding: 14px; } }
@media print { .execution-report-page > .workspace-page-heading { display: none; } .execution-report-page, .execution-report-page > :deep(.execution-report) { padding: 0; border: 0; } }
</style>
