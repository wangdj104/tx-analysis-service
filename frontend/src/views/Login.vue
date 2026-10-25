<template>
  <main class="login-page">
    <header class="login-brand">
      <img :src="platformBranding.logo" alt="" class="brand-logo" />
      <div class="brand-copy">
        <span class="brand-name">{{ platformBranding.platformName }}</span>
        <span class="brand-description">{{ platformBranding.organizationName }}</span>
      </div>
    </header>

    <div class="login-layout">
      <section class="login-intro" aria-labelledby="intro-title">
        <p class="intro-eyebrow"><span></span> Care for the little things, every day</p>
        <h1 id="intro-title">A little care,<br />every day.</h1>
        <p class="intro-description">Daily readings, appointments, and care records,<br />together in a calmer space for you and your family.</p>

        <picture class="health-illustration">
          <source media="(max-width: 800px)" :srcset="careMomentsSmall" />
          <img
            :src="careMoments"
            alt=""
            width="440"
            height="280"
            loading="eager"
            decoding="async"
          />
        </picture>
        <p class="intro-footer">Medical Records <span>·</span> Daily Monitoring <span>·</span> Trend Analysis</p>
      </section>

      <section class="login-card" aria-labelledby="login-title">
        <div class="login-heading">
          <div class="login-welcome">
            <p class="welcome-label">Welcome back</p>
            <img
              :src="careMomentsSmall"
              alt=""
              class="mobile-care-illustration"
              width="180"
              height="112"
              loading="lazy"
              decoding="async"
            />
          </div>
          <h2 id="login-title">Sign in to {{ platformBranding.platformName }}</h2>
          <p class="login-subtitle">Your daily care, one clear step at a time.</p>
        </div>

        <el-form
          ref="loginFormRef"
          :model="loginForm"
          :rules="loginRules"
          class="login-form"
          label-position="top"
          @submit.prevent="handleLogin"
        >
          <el-form-item prop="username" label="Username">
            <el-input
              v-model="loginForm.username"
              name="username"
              autocomplete="username"
              placeholder="Enter your username"
              size="large"
              :prefix-icon="User"
            />
          </el-form-item>

          <el-form-item prop="password" label="Password">
            <el-input
              v-model="loginForm.password"
              name="password"
              autocomplete="current-password"
              type="password"
              placeholder="Enter your password"
              size="large"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>

          <el-button
            type="primary"
            native-type="submit"
            size="large"
            :loading="loading"
            class="login-button"
          >
            {{ loading ? 'Signing in…' : 'Sign In' }}
            <el-icon v-if="!loading"><ArrowRight /></el-icon>
          </el-button>
        </el-form>

        <p class="login-note"><el-icon><Lock /></el-icon>Sign in with an active account</p>
      </section>
    </div>

    <footer class="page-footer">{{ platformBranding.ownershipText }}</footer>
  </main>
</template>

<script setup>
import { ref, reactive, watch, onBeforeUnmount } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { ElMessage } from 'element-plus';
import { User, Lock, ArrowRight } from '@element-plus/icons-vue';
import { login, saveAuthSession, clearAuthSession } from '@/api/auth';
import careMoments from '@/assets/illustrations/care-moments.webp';
import careMomentsSmall from '@/assets/illustrations/care-moments-small.webp';
import { platformBranding } from '@/utils/platformBranding';
import { captureAuthSession } from '@/utils/authSession';
import { assistanceAfterLogin, captureAssistanceLoginRedirect } from '@/utils/assistanceLogin';

const router = useRouter();
const route = useRoute();
const loginFormRef = ref(null);
const loading = ref(false);
let attempt = 0, disposed = false;
// 路由离开再回来也会退役旧登录，不让迟到结果覆盖新账号或新入口。
watch(() => route.fullPath, () => { attempt++; loading.value = false; }, { flush: 'sync' });
onBeforeUnmount(() => { disposed = true; attempt++; });
function sameAuth(snapshot) {
  const current = captureAuthSession();
  return snapshot.token === current.token && snapshot.revision === current.revision;
}

const loginForm = reactive({
  username: '',
  password: ''
});

const loginRules = {
  username: [
    { required: true, message: 'Enter your username', trigger: 'blur' }
  ],
  password: [
    { required: true, message: 'Enter your password', trigger: 'blur' },
    { min: 6, message: 'Password must be at least 6 characters', trigger: 'blur' }
  ]
};

const handleLogin = async () => {
  if (!loginFormRef.value || loading.value || disposed) return;
  const id = ++attempt, fullPath = route.fullPath;
  const navigation = captureAssistanceLoginRedirect(fullPath);
  let auth = captureAuthSession();
  const ownsView = () => !disposed && id === attempt && route.fullPath === fullPath &&
    navigation.epoch === captureAssistanceLoginRedirect(route.fullPath).epoch;
  const ownsAttempt = () => ownsView() && sameAuth(auth);

  await loginFormRef.value.validate(async (valid) => {
    if (valid && !loading.value && ownsAttempt()) {
      loading.value = true;
      try {
        clearAuthSession();
        auth = captureAuthSession();
        const res = await login(loginForm);
        if (!ownsAttempt()) return;

        if (res.code === 200) {
          saveAuthSession(res.data);
          ElMessage.success('Signed in successfully');
          router.replace(assistanceAfterLogin(fullPath) || '/monitoring');
        } else {
          ElMessage.error(res.msg || 'Sign-in failed');
        }
      } catch (error) {
        if (!ownsAttempt()) return;
        ElMessage.error(error.message || 'Sign-in failed. Check your network connection.');
      } finally {
        if (!disposed && id === attempt) loading.value = false;
      }
    }
  });
};
</script>

<style scoped>
.login-page {
  --login-green: var(--care-700);
  --login-ink: var(--ink-950);
  --login-muted: var(--ink-500);
  --login-border: var(--control-border);
  --login-danger: var(--danger);
  box-sizing: border-box;
  min-height: 100vh;
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  padding: 34px max(32px, calc((100vw - 1180px) / 2));
  color: var(--login-ink);
  background: var(--page);
}
.login-brand { display: flex; align-items: center; gap: 12px; max-width: calc(100% - 260px); }
.brand-logo { width: 46px; height: 46px; flex-shrink: 0; }
.brand-copy { min-width: 0; display: flex; flex-direction: column; gap: 4px; overflow-wrap: anywhere; }
.brand-name { font-size: 20px; font-weight: 700; letter-spacing: -.02em; }
.brand-description { color: var(--login-muted); font-size: 12px; line-height: 1.6; }
.login-layout { width: 100%; max-width: 1080px; margin: auto; padding: 64px 0; display: grid; grid-template-columns: minmax(0, 1fr) 420px; align-items: center; gap: 96px; }
.login-intro { min-width: 0; }
.intro-eyebrow { display: flex; align-items: center; gap: 9px; color: var(--login-green); font-size: 13px; font-weight: 600; margin: 0 0 22px; line-height: 1.6; }
.intro-eyebrow span { width: 7px; height: 7px; border-radius: 50%; background: var(--care-600); flex-shrink: 0; }
.login-intro h1 { margin: 0; font-size: clamp(36px, 3.4vw, 48px); line-height: 1.28; letter-spacing: -.035em; font-weight: 650; }
.intro-description { margin: 22px 0 0; font-size: 15px; line-height: 1.9; color: var(--login-muted); }
.intro-footer { margin: 0; color: var(--login-muted); font-size: 13px; line-height: 1.8; }
.intro-footer span { margin: 0 9px; }
.health-illustration { box-sizing: border-box; display: block; width: min(100%, 440px); height: 280px; margin: 28px 0 22px; border: 1px solid var(--line); border-radius: 28px; background: var(--care-50); overflow: hidden; }
.health-illustration img { box-sizing: border-box; display: block; width: 100%; height: 100%; padding: 8px 12px; object-fit: contain; }
.login-heading { position: relative; }
.mobile-care-illustration { display: none; }
.login-card { box-sizing: border-box; min-width: 0; width: 100%; padding: 40px 36px 32px; background: var(--paper); border: 1px solid var(--line); border-radius: 24px; box-shadow: var(--app-shadow-panel); }
.welcome-label { color: var(--login-green); font-size: 13px; font-weight: 600; margin: 0 0 12px; }
.login-heading h2 { margin: 0; font-size: 27px; line-height: 1.4; font-weight: 650; letter-spacing: -.025em; overflow-wrap: anywhere; }
.login-subtitle { color: var(--login-muted); font-size: 14px; line-height: 1.8; margin: 12px 0 0; }
.login-form { margin-top: 30px; }
.login-form :deep(.el-form-item) { margin-bottom: 24px; }
.login-form :deep(.el-form-item__label) { padding: 0; margin-bottom: 9px; color: var(--ink-800); font-weight: 500; font-size: 14px; line-height: 22px; }
.login-form :deep(.el-input__wrapper) { min-height: 48px; box-sizing: border-box; padding: 0 14px; border-radius: 11px; background: var(--paper); box-shadow: 0 0 0 1px var(--login-border) inset; transition: box-shadow .18s ease; }
.login-form :deep(.el-input__wrapper:hover) { box-shadow: 0 0 0 1px var(--login-green) inset; }
.login-form :deep(.el-input__wrapper.is-focus) { box-shadow: 0 0 0 2px var(--login-green) inset; outline: 2px solid var(--login-green); outline-offset: 3px; }
.login-form :deep(.el-input__inner) { font-size: 15px; color: var(--login-ink); }
.login-form :deep(.el-input__inner::placeholder) { color: var(--login-muted); opacity: 1; }
.login-form :deep(.el-input__prefix) { color: var(--login-muted); margin-right: 4px; }
.login-form :deep(.el-input__password) { min-width: 32px; color: var(--login-muted); }
.login-form :deep(.el-form-item.is-error .el-input__wrapper) { box-shadow: 0 0 0 1px var(--login-danger) inset; }
.login-form :deep(.el-form-item__error) { padding-top: 5px; color: var(--login-danger); font-size: 12px; line-height: 1.5; }
.login-form :deep(.el-form-item.is-required .el-form-item__label::before) { color: var(--login-danger); }
.login-button { --el-button-bg-color: var(--care-700); --el-button-border-color: var(--care-700); --el-button-hover-bg-color: var(--care-800); --el-button-hover-border-color: var(--care-800); --el-button-active-bg-color: var(--care-800); --el-button-active-border-color: var(--care-800); width: 100%; min-height: 48px; height: auto; margin-top: 8px; padding-block: 14px; border-radius: 11px; font-size: 15px; font-weight: 600; }
.login-button .el-icon { margin-left: 10px; }
.login-button:focus-visible { outline: 3px solid var(--login-green) !important; outline-offset: 3px; }
.login-note { display: flex; justify-content: center; align-items: flex-start; gap: 7px; margin: 24px 0 0; color: var(--login-muted); font-size: 13px; line-height: 1.6; text-align: center; }
.login-note .el-icon { flex-shrink: 0; margin-top: 4px; }
.page-footer { display: flex; flex-wrap: wrap; justify-content: center; gap: 8px 16px; color: var(--login-muted); font-size: 12px; line-height: 1.8; text-align: center; overflow-wrap: anywhere; }
@media (max-width: 1050px) { .login-layout { gap: 48px; grid-template-columns: minmax(0, 1fr) 390px; } .login-card { padding: 36px 28px 28px; } }
@media (max-width: 800px) {
  .login-page { padding: 30px 24px 24px; }
  .login-brand { max-width: 100%; }
  .login-layout { max-width: 440px; display: block; padding: 36px 0; }
  .login-intro { display: none; }
  .login-card { padding: 34px 30px 28px; }
  .login-welcome { display: flex; align-items: center; justify-content: space-between; gap: 8px; min-height: 112px; margin: -34px -30px 26px; padding: 4px 16px 4px 26px; border-bottom: 1px solid var(--line); border-radius: 23px 23px 0 0; background: var(--care-50); }
  .login-welcome .welcome-label { margin: 0; font-size: 14px; line-height: 1.7; }
  .mobile-care-illustration { display: block; flex: 0 1 180px; min-width: 0; width: 180px; height: 112px; object-fit: contain; }
  .login-form { margin-top: 26px; }
  .brand-logo { width: 42px; height: 42px; }
  .brand-name { font-size: 19px; }
}
@media (max-width: 420px) { .login-page { padding: 24px 18px; } .login-card { padding: 30px 22px 26px; } .login-welcome { margin: -30px -22px 24px; padding-left: 22px; padding-right: 8px; } .mobile-care-illustration { height: 104px; flex-basis: 150px; } .login-heading h2 { font-size: 24px; } }
@media (prefers-reduced-motion: reduce) { .login-form :deep(.el-input__wrapper) { transition: none; } }
</style>
