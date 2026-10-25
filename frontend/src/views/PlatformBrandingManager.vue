<template>
  <div class="branding-page">
    <WorkspacePageHeader  title="Platform Branding" description="Keep the product identity consistent across sign-in, desktop, mobile, and page ownership." eyebrow="Platform settings">
          <template #actions>
            <el-button type="primary" :loading="saving" @click="save">Save and Apply</el-button>
          </template>
        </WorkspacePageHeader>
    <div class="branding-layout">
      <el-card shadow="never" class="branding-form-card">
        <el-form label-position="top">
          <el-form-item label="Platform name"><el-input v-model="form.platformName" maxlength="80" show-word-limit /></el-form-item>
          <el-form-item label="Company or hospital name"><el-input v-model="form.organizationName" maxlength="120" show-word-limit placeholder="Shown below the platform name" /></el-form-item>
          <el-form-item label="Platform logo">
            <div class="logo-editor"><img :src="safeLogo" alt="Logo preview" /><div><el-upload :show-file-list="false" :auto-upload="false" accept="image/png,image/jpeg,image/webp,image/svg+xml" :on-change="selectLogo"><el-button>Choose image</el-button></el-upload><small>PNG, JPEG, WebP or SVG, up to 1 MB.</small></div></div>
            <el-input v-model="form.logo" placeholder="Or enter /path or an HTTPS image URL" />
          </el-form-item>
          <el-form-item label="Page background"><div class="color-editor"><el-color-picker v-model="form.pageBackground" /><el-input v-model="form.pageBackground" maxlength="7" /></div></el-form-item>
          <el-form-item label="Centered ownership text"><el-input v-model="form.ownershipText" type="textarea" :rows="3" maxlength="240" show-word-limit /></el-form-item>
        </el-form>
      </el-card>
      <section class="branding-preview" :style="{ backgroundColor: validColor }" aria-label="Live branding preview">
        <div class="preview-window"><header><img :src="safeLogo" alt="" /><div><strong>{{ form.platformName || 'Platform name' }}</strong><small>{{ form.organizationName || 'Company or hospital' }}</small></div></header><main><span>LIVE PREVIEW</span><h2>{{ form.platformName || 'Platform name' }}</h2><p>Your platform content appears here with the selected page background.</p></main><footer>{{ form.ownershipText || 'Ownership text' }}</footer></div>
      </section>
    </div>
  </div>
</template>
<script setup>
import WorkspacePageHeader from '@/components/WorkspacePageHeader.vue';
import { computed, reactive, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { DEFAULT_BRANDING, platformBranding, applyPlatformBranding, resolvePlatformLogo } from '@/utils/platformBranding';
import { savePlatformBranding } from '@/api/platformBranding';
const form = reactive({ platformName: platformBranding.platformName, organizationName: platformBranding.organizationName, logo: platformBranding.configuredLogo, pageBackground: platformBranding.pageBackground, ownershipText: platformBranding.ownershipText });
const saving = ref(false);
const validColor = computed(() => /^#[0-9a-f]{6}$/i.test(form.pageBackground) ? form.pageBackground : '#f5f7fb');
const safeLogo = computed(() => /^(\/|https:\/\/|data:image\/(png|jpeg|webp|svg\+xml);base64,)/i.test(form.logo || '') ? resolvePlatformLogo(form.logo) : DEFAULT_BRANDING.logo);
function selectLogo(file) { if (!file.raw || file.size > 1024 * 1024) { ElMessage.error('Choose an image no larger than 1 MB.'); return; } const reader = new FileReader(); reader.onload = () => { form.logo = String(reader.result); }; reader.readAsDataURL(file.raw); }
async function save() { if (!form.platformName.trim() || !form.ownershipText.trim() || !/^#[0-9a-f]{6}$/i.test(form.pageBackground)) { ElMessage.error('Complete the required fields and use a six-digit hex background color.'); return; } saving.value = true; try { const result = await savePlatformBranding(form); applyPlatformBranding(result.data); ElMessage.success('Platform branding saved and applied.'); } finally { saving.value = false; } }
</script>
<style scoped>
.branding-page{max-width:1320px;margin:0 auto;padding:30px 32px 54px}.branding-heading{display:flex;align-items:flex-start;justify-content:space-between;gap:24px;margin-bottom:22px}.branding-heading span{font-size:11px;font-weight:700;letter-spacing:.14em;color:var(--care-700)}.branding-heading h1{margin:7px 0;font-size:30px}.branding-heading p{margin:0;color:var(--ink-500)}.branding-layout{display:grid;grid-template-columns:minmax(360px,.9fr) minmax(420px,1.1fr);gap:22px}.branding-form-card{border-radius:16px}.logo-editor{display:flex;align-items:center;gap:16px;margin-bottom:12px}.logo-editor img{width:64px;height:64px;object-fit:contain;padding:7px;border:1px solid var(--line);border-radius:14px;background:var(--paper)}.logo-editor small{display:block;margin-top:7px;color:var(--ink-500)}.color-editor{display:flex;align-items:center;gap:10px;width:230px}.branding-preview{min-height:560px;padding:32px;border:1px solid var(--line);border-radius:18px;transition:background-color .2s}.preview-window{height:100%;min-height:496px;display:flex;flex-direction:column;border:1px solid var(--line);border-radius:15px;background:var(--paper);box-shadow:0 20px 50px rgb(32 63 55 / 10%);overflow:hidden}.preview-window header{display:flex;align-items:center;gap:12px;padding:18px 22px;border-bottom:1px solid var(--line-soft)}.preview-window header img{width:40px;height:40px;object-fit:contain}.preview-window header strong,.preview-window header small{display:block}.preview-window header small{color:var(--ink-500)}.preview-window main{flex:1;padding:60px 44px}.preview-window main span{font-size:10px;letter-spacing:.15em;color:var(--care-700)}.preview-window main h2{font-size:28px;margin:10px 0}.preview-window main p{color:var(--ink-500)}.preview-window footer{padding:18px;text-align:center;color:var(--ink-500);font-size:12px;border-top:1px solid var(--line-soft)}@media(max-width:900px){.branding-page{padding:20px 16px 100px}.branding-heading{align-items:stretch;flex-direction:column}.branding-layout{grid-template-columns:1fr}.branding-preview{min-height:430px;padding:15px}.preview-window{min-height:400px}}
</style>

<style scoped>
/* Record workspace: action hierarchy and content that adapts to narrow screens. */
.record-patient-context { margin: 0; color: var(--ink-600); font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
.record-patient-context strong { color: var(--ink-800); font-weight: 600; }
.branding-layout { align-items: start; grid-template-columns: minmax(0, .95fr) minmax(0, 1.05fr); gap: 28px; }
.branding-preview { min-width: 0; position: sticky; top: 20px; }
.preview-window header > div { min-width: 0; overflow-wrap: anywhere; }
.preview-window main, .preview-window footer { overflow-wrap: anywhere; }
.logo-editor { flex-wrap: wrap; }
.color-editor { max-width: 100%; }
@media (max-width: 1000px) { .branding-layout { grid-template-columns: minmax(0, 1fr); } .branding-preview { position: static; } }
@media (max-width: 640px) { .preview-window main { padding: 36px 22px; } .preview-window main h2 { font-size: 24px; } }
</style>
