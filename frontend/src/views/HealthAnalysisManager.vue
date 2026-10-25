<template>
  <el-container class="module-page health-analysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader title="Health insights" description="Explore patterns in your records and prepare for the next step in care." eyebrow="UNDERSTAND & REVIEW"><el-tag effect="plain">{{ currentTitle }}</el-tag></WorkspacePageHeader>

        <div v-if="activeTab === 'complication'" class="content-panel">
          <ComplicationTrackingManager />
        </div>
        <div v-if="activeTab === 'alert'" class="content-panel">
          <AlertManager />
        </div>
        <div v-if="activeTab === 'bp-pattern'" class="content-panel">
          <BpPatternManager />
        </div>
        <div v-if="activeTab === 'nutrition'" class="content-panel">
          <NutritionDiaryManager />
        </div>
        <div v-if="activeTab === 'nutrition-assessment'" class="content-panel">
          <NutritionAssessmentManager />
        </div>
        <div v-if="activeTab === 'health-report'" class="content-panel">
          <HealthReportManager />
        </div>
        <div v-if="activeTab === 'data-export'" class="content-panel">
          <DataExportManager />
        </div>
        <div v-if="activeTab === 'automation'" class="content-panel">
          <HealthAutomationManager />
        </div>
      </div>
    </el-main>
  </el-container>
</template>

<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import { ref, computed, onMounted, watch } from 'vue';
import { useRoute } from 'vue-router';
import ComplicationTrackingManager from '@/views/ComplicationTrackingManager.vue';
import AlertManager from '@/views/AlertManager.vue';
import BpPatternManager from '@/views/BpPatternManager.vue';
import NutritionDiaryManager from '@/views/NutritionDiaryManager.vue';
import NutritionAssessmentManager from '@/views/NutritionAssessmentManager.vue';
import HealthReportManager from '@/views/HealthReportManager.vue';
import DataExportManager from '@/views/DataExportManager.vue';
import HealthAutomationManager from '@/views/HealthAutomationManager.vue';

const route = useRoute();

const activeTab = ref('complication');

const tabInfo = {
  complication: { title: 'Complication Tracking', subtitle: 'Record dialysis-related complications and follow their severity and outcome over time.' },
  alert: { title: 'Health Alerts', subtitle: 'Configure threshold rules and document the response to abnormal results.' },
  'bp-pattern': { title: 'Blood Pressure Pattern Analysis', subtitle: 'Review variability, orthostatic changes, and relationships with weight gain.' },
  nutrition: { title: 'Nutrition Diary', subtitle: 'Record daily intake and follow nutrition and fluid patterns.' },
  'nutrition-assessment': { title: 'Nutrition Assessment', subtitle: 'Combine diet, body measurements, and laboratory data to screen nutrition risk.' },
  'health-report': { title: 'Health Report', subtitle: 'Generate a consolidated report covering dialysis, vital signs, and nutrition.' },
  'data-export': { title: 'Data Export', subtitle: 'Export selected health data for clinician review or personal archiving.' },
  automation: { title: 'Automated Health Analysis', subtitle: 'Create scheduled analysis drafts that always require human review before sharing.' }
};

const currentTitle = computed(() => tabInfo[activeTab.value]?.title || 'Health Analytics');
const currentSubtitle = computed(() => tabInfo[activeTab.value]?.subtitle || '');

function resolveTab(query) {
  const value = Array.isArray(query) ? query[0] : query;
  const q = typeof value === 'string' ? value.toLowerCase() : '';
  if (q === 'alert' || q === 'bp-pattern' || q === 'nutrition' || q === 'nutrition-assessment' || q === 'health-report' || q === 'data-export' || q === 'complication' || q === 'automation') return q;
  return 'complication';
}

onMounted(() => {
  activeTab.value = resolveTab(route.query.tab);
});

watch(() => route.query.tab, (newTab) => {
  activeTab.value = resolveTab(newTab);
});
</script>

<style scoped src="@/styles/module-layout.css"></style>

<style scoped>
.health-analysis-manager .page-inner { max-width: 1400px; }
.health-analysis-manager > .main-content { overflow: visible; }
.health-analysis-manager .content-panel { padding: 0; border: 0; border-radius: 0; background: transparent; box-shadow: none; }
.health-analysis-manager :deep(.module-page) { height: auto; min-height: 0; background: transparent; border: 0; }
.health-analysis-manager :deep(.module-page > .el-container), .health-analysis-manager :deep(.module-page.el-container) { height: auto; min-height: 0; }
.health-analysis-manager :deep(.module-page .el-main) { padding: 0; overflow: visible; height: auto; }
.health-analysis-manager :deep(.module-page .page-inner) { max-width: none; padding: 0; }
.health-analysis-manager :deep(.module-page .content-panel) { animation: none; }
@media (max-width: 768px) { .health-analysis-manager .page-inner { padding: 18px 14px 26px; } }
</style>
