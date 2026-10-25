<template>
  <el-container class="module-page health-analysis-manager">
    <el-main class="main-content">
      <div class="page-inner">
        <WorkspacePageHeader title="健康洞察" description="从健康记录中了解变化，为下一步照护做好准备。" eyebrow="了解与回顾"><el-tag effect="plain">{{ currentTitle }}</el-tag></WorkspacePageHeader>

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
  complication: { title: '并发症跟踪', subtitle: '记录透析相关并发症，持续跟踪严重程度与转归。' },
  alert: { title: '健康告警', subtitle: '配置阈值规则，并记录异常结果的处置过程。' },
  'bp-pattern': { title: '血压规律分析', subtitle: '分析血压波动、体位变化及其与体重增长的关系。' },
  nutrition: { title: '营养日记', subtitle: '记录每日摄入，跟踪营养和液体摄入规律。' },
  'nutrition-assessment': { title: '营养评估', subtitle: '结合饮食、人体测量和检验数据筛查营养风险。' },
  'health-report': { title: '健康报告', subtitle: '生成涵盖透析、生命体征和营养状况的综合报告。' },
  'data-export': { title: '数据导出', subtitle: '导出选定健康数据，供医生查看或个人归档。' },
  automation: { title: '自动健康分析', subtitle: '创建定时分析草稿，分享前始终需要人工审核。' }
};

const currentTitle = computed(() => tabInfo[activeTab.value]?.title || '健康分析');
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
