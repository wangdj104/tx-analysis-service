<template>
  <component :is="activePage" />
</template>

<script setup>
import { computed } from 'vue';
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
const pages = new Map([
  ['complication', ComplicationTrackingManager],
  ['alert', AlertManager],
  ['bp-pattern', BpPatternManager],
  ['nutrition', NutritionDiaryManager],
  ['nutrition-assessment', NutritionAssessmentManager],
  ['health-report', HealthReportManager],
  ['data-export', DataExportManager],
  ['automation', HealthAutomationManager]
]);

// 首次渲染就选中目标页，避免先挂载并发症页并请求无关数据。
const activePage = computed(() => {
  const tab = route.query.tab;
  const value = Array.isArray(tab) ? tab[0] : tab;
  return pages.get(typeof value === 'string' ? value.toLowerCase() : '') || ComplicationTrackingManager;
});
</script>
