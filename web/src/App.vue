<template>
  <a class="skip" href="#main">跳到正文</a>
  <AppHeader />
  <main id="main" tabindex="-1">
    <RouterView />
  </main>
  <AppFooter v-if="!route.meta.bare" />
  <LoginDialog v-if="authDialogUsed" />
  <ConfirmHost v-if="confirmUsed" />
  <ToastHost />
</template>

<script setup>
import { defineAsyncComponent, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppFooter from './components/layout/AppFooter.vue'
import AppHeader from './components/layout/AppHeader.vue'
import ToastHost from './components/ui/ToastHost.vue'
import { pendingConfirm } from './components/ui/confirm'
import { useNotifications } from './composables/useNotifications'
import { useSite } from './composables/useSite'
import { useUser } from './composables/useUser'

// 对话框第一次用到时才下载
const LoginDialog = defineAsyncComponent(() => import('./components/layout/LoginDialog.vue'))
const ConfirmHost = defineAsyncComponent(() => import('./components/ui/ConfirmHost.vue'))

const route = useRoute()
const router = useRouter()
const { token, showAuthDialog, openAuth, refreshMe } = useUser()
const { startPolling, stopPolling } = useNotifications()
const { loadSite } = useSite()

const authDialogUsed = ref(false)
const confirmUsed = ref(false)
watch(showAuthDialog, (open) => open && (authDialogUsed.value = true), { immediate: true })
watch(pendingConfirm, (value) => value && (confirmUsed.value = true))

// 需要登录的页面会带着 ?login=1&redirect=... 跳回首页，见 router/index.js
watch(
  () => [route.query.login, route.query.redirect],
  ([login, redirect]) => {
    if (login === '1' && !token.value) openAuth('login', typeof redirect === 'string' ? redirect : '')
  },
  { immediate: true }
)

watch(
  token,
  (value) => {
    if (value) {
      startPolling()
      return
    }
    stopPolling()
    if (route.meta.requiresAuth) router.replace('/')
  },
  { immediate: true }
)

onMounted(() => {
  loadSite()
  // 登录失效时 request.js 会清空会话，由上面的 watch 处理跳转
  if (token.value) refreshMe().catch(() => {})
})
onBeforeUnmount(stopPolling)
</script>

<style scoped>
.skip {
  position: fixed;
  z-index: 100;
  top: 8px;
  left: 8px;
  padding: 8px 14px;
  border-radius: var(--radius-sm);
  background: var(--accent);
  color: var(--accent-ink);
  transform: translateY(-200%);
}

.skip:focus {
  transform: none;
}

main:focus-visible {
  box-shadow: none;
}
</style>
