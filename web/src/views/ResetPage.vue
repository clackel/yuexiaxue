<template>
  <div class="page reset">
    <header class="page-head"><h1>设置新密码</h1></header>
    <UiEmpty v-if="!token" text="链接不完整，请重新打开站长发给你的链接" />
    <form v-else class="form" @submit.prevent="submit">
      <div class="field">
        <label for="reset-password">新密码</label>
        <input
          id="reset-password"
          v-model="password"
          class="input"
          type="password"
          autocomplete="new-password"
          minlength="8"
          maxlength="72"
          required
        />
        <span class="meta">至少 8 位，包含字母和数字</span>
      </div>
      <UiButton type="submit" variant="primary" :loading="saving">保存新密码</UiButton>
    </form>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { userApi } from '../api'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import { toast } from '../components/ui/toast'
import { usePageTitle } from '../composables/usePageTitle'
import { useUser } from '../composables/useUser'

const route = useRoute()
const router = useRouter()
const { clearSession, openAuth } = useUser()
// 令牌放在 # 后面，不会发给服务器或出现在日志里；读出来后从地址栏去掉
const token = ref(route.hash.slice(1))
const password = ref('')
const saving = ref(false)

const submit = async () => {
  saving.value = true
  try {
    await userApi.resetPassword(token.value, password.value)
    clearSession()
    toast.success('新密码已生效，请重新登录')
    await router.replace('/')
    openAuth('login')
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    saving.value = false
  }
}

usePageTitle('设置新密码')
onMounted(() => token.value && window.history.replaceState(window.history.state, '', route.path))
</script>

<style scoped>
.reset {
  max-width: 480px;
}

.form {
  display: grid;
  justify-items: start;
  gap: 18px;
}

.field {
  width: 100%;
}
</style>
