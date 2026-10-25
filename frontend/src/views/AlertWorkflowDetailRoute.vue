<template><main class="aw aw-route">
  <WorkspacePageHeader title="Alert follow-up" description="Review source evidence, follow-up records, and the available next steps." eyebrow="CARE FOLLOW-UP"><template #actions><router-link class="aw-link" to="/care">{{t('back')}}</router-link></template></WorkspacePageHeader>
  <p v-if="blocked" role="alert">{{t('pendingLeave')}}</p><FollowUpDetail v-if="patientId&&alertId" ref="detail" :patient-id="patientId" :alert-id="alertId" :selected-patient-id="selectedPatientId" /><p v-else>{{t('selectPatient')}}</p></main></template>
<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue'
import {computed,ref,onMounted,onUnmounted} from 'vue'
import {useRoute,onBeforeRouteLeave,onBeforeRouteUpdate} from 'vue-router'
import {useCurrentPatient} from '@/composables/useCurrentPatient'
import FollowUpDetail from '@/components/alert-workflow/FollowUpDetail.vue'
import {t} from '@/utils/alertWorkflowCopy'
const route=useRoute(),{currentPatientId:selectedPatientId}=useCurrentPatient(),detail=ref(null),blocked=ref(false),alertId=computed(()=>Number(route.params.id))
const validId=value=>Number.isSafeInteger(Number(value))&&Number(value)>0
// Deep links have their own authorized context; they never mutate global patient selection.
const patientId=computed(()=>route.query.patientId===undefined?selectedPatientId.value:validId(route.query.patientId)?Number(route.query.patientId):null)
function guard(){const allowed=detail.value?.guardLeave()!==false;blocked.value=!allowed;return allowed}
function contextChange(event){if(!guard()){event.preventDefault();event.stopImmediatePropagation()}}
onBeforeRouteLeave(guard);onBeforeRouteUpdate(guard)
function beforeUnload(event){if(!guard()){event.preventDefault();event.returnValue=''}}
onMounted(()=>{window.addEventListener('care-plan-before-context-change',contextChange);window.addEventListener('beforeunload',beforeUnload)})
onUnmounted(()=>{window.removeEventListener('care-plan-before-context-change',contextChange);window.removeEventListener('beforeunload',beforeUnload)})
</script>
<style scoped>
.aw-route { box-sizing: border-box; max-width: 1200px; min-width: 0; margin: auto; padding: 28px 32px; }
.aw-route > :deep(.aw) { padding: 22px; border: 1px solid var(--line); border-radius: 16px; background: var(--paper); }
.aw-route > [role="alert"] { margin-block: 16px; padding: 14px 18px; border-left: 3px solid var(--warning); background: var(--warning-soft); line-height: 1.7; }
@media(max-width:600px) { .aw-route { padding: 18px 14px; } .aw-route > :deep(.aw) { padding: 14px; } }
</style>
