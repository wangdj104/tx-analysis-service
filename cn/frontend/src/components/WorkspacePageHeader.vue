<template>
  <header class="workspace-page-heading" :aria-labelledby="titleId || undefined">
    <div class="workspace-page-heading__copy">
      <p v-if="eyebrow" class="workspace-page-heading__eyebrow"><span aria-hidden="true"></span>{{ eyebrow }}</p>
      <component :is="headingTag" :id="titleId || undefined" class="workspace-page-heading__title"><slot name="title">{{ title }}</slot></component>
      <p v-if="description" class="workspace-page-heading__description">{{ description }}</p>
      <div v-if="$slots.default" class="workspace-page-heading__context"><slot /></div>
    </div>
    <div v-if="$slots.actions" class="workspace-page-heading__actions"><slot name="actions" /></div>
  </header>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  title: { type: String, default: '' },
  description: { type: String, default: '' },
  eyebrow: { type: String, default: '' },
  titleId: { type: String, default: '' },
  headingLevel: { type: [Number, String], default: 1 }
})
const headingTag = computed(() => 'h' + Math.min(6, Math.max(1, Number(props.headingLevel) || 1)))
</script>

<style scoped>
.workspace-page-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 20px;
  padding: 0 0 14px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--line, #e3e8df);
  min-width: 0;
}
.workspace-page-heading__copy { flex: 1 1 280px; min-width: 0; }
.workspace-page-heading__eyebrow {
  display: flex; align-items: center; gap: 8px;
  margin: 0 0 4px; color: var(--ink-500, #66745f);
  font-size: 12px; font-weight: 500; line-height: 1.5; letter-spacing: .05em;
}
.workspace-page-heading__eyebrow span { width: 18px; height: 1px; background: var(--care-500, #719879); }
.workspace-page-heading__title {
  margin: 0; color: var(--ink-950, #243e37);
  font-size: clamp(23px, 2vw, 28px); font-weight: 650; line-height: 1.35;
  letter-spacing: -.02em; overflow-wrap: anywhere;
}
.workspace-page-heading__description {
  margin: 5px 0 0; max-width: 76ch; color: var(--ink-500, #66745f);
  font-size: 14px; line-height: 1.8; overflow-wrap: anywhere;
}
.workspace-page-heading__context { margin-top: 6px; min-width: 0; overflow-wrap: anywhere; }
.workspace-page-heading__actions {
  display: flex; flex: 0 1 auto; align-items: center; justify-content: flex-end;
  flex-wrap: wrap; gap: 10px; max-width: 100%; min-width: 0;
}
.workspace-page-heading__actions :deep(.el-button) { margin: 0; min-height: 44px; max-width: 100%; height: auto; white-space: normal; line-height: 1.4; }
.workspace-page-heading__actions :deep(.el-button > span) { min-width: 0; overflow-wrap: anywhere; }
.workspace-page-heading__actions :deep(.el-select),
.workspace-page-heading__actions :deep(.el-input),
.workspace-page-heading__actions :deep(.el-date-editor) { max-width: 100%; }
@media (max-width: 768px) {
  .workspace-page-heading { gap: 10px; padding-bottom: 12px; margin-bottom: 12px; }
  .workspace-page-heading__copy { flex-basis: 100%; }
  .workspace-page-heading__eyebrow { display: none; }
  .workspace-page-heading__title { font-size: 22px; }
  .workspace-page-heading__description { font-size: 14px; }
  .workspace-page-heading__actions { flex: 1 1 100%; justify-content: flex-start; padding: 0; }
}
</style>
