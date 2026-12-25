<template>
  <UiDialog
    v-model:open="showAuthDialog"
    :title="isLoginMode ? '登录' : '注册'"
    width="400px"
    @open-focus="focusUsername"
  >
    <img v-if="settings.loginImage" class="login-image" :src="thumbUrl(settings.loginImage, 1200)" alt="" />
    <form class="login-form" @submit.prevent="submit">
      <div class="field">
        <label for="login-username">用户名</label>
        <input
          id="login-username"
          v-model.trim="authForm.username"
          class="input"
          autocomplete="username"
          autocapitalize="none"
          maxlength="20"
          required
        />
      </div>
      <div class="field">
        <label for="login-password">密码</label>
        <input
          id="login-password"
          v-model="authForm.password"
          class="input"
          type="password"
          :autocomplete="isLoginMode ? 'current-password' : 'new-password'"
          maxlength="72"
          required
        />
        <span v-if="!isLoginMode" class="meta">至少 8 位，包含字母和数字</span>
      </div>
      <template v-if="!isLoginMode">
        <div class="field">
          <label for="login-nickname">昵称（选填）</label>
          <input id="login-nickname" v-model.trim="authForm.nickname" class="input" maxlength="30" />
        </div>
        <div class="field">
          <label for="login-invite">邀请码</label>
          <input
            id="login-invite"
            v-model.trim="authForm.inviteCode"
            class="input"
            autocomplete="off"
            maxlength="32"
            required
          />
          <span class="meta">找站长要一个</span>
        </div>
      </template>
      <UiButton type="submit" variant="primary" :loading="authLoading">{{ isLoginMode ? '登录' : '注册' }}</UiButton>
    </form>
    <p class="login-switch">
      {{ isLoginMode ? '有邀请码？' : '已经有账号？' }}
      <button type="button" @click="isLoginMode = !isLoginMode">{{ isLoginMode ? '注册新账号' : '去登录' }}</button>
    </p>
    <p v-if="isLoginMode" class="meta">忘记密码时，请联系站长重置。</p>
  </UiDialog>
</template>

<script setup>
import { useRouter } from 'vue-router'
import UiButton from '../ui/UiButton.vue'
import UiDialog from '../ui/UiDialog.vue'
import { useSite } from '../../composables/useSite'
import { useUser } from '../../composables/useUser'
import { thumbUrl } from '../../utils/media'

const router = useRouter()
const { settings } = useSite()
const { showAuthDialog, isLoginMode, authForm, authLoading, doLogin, doRegister, consumeAuthRedirect } = useUser()

// 默认会聚焦到关闭按钮，改为直接可以输入用户名
const focusUsername = (event) => {
  event.preventDefault()
  document.getElementById('login-username')?.focus()
}

const submit = async () => {
  try {
    if (!isLoginMode.value) {
      await doRegister()
      return
    }
    await doLogin()
    const redirect = consumeAuthRedirect()
    // 只跳转站内地址
    if (redirect.startsWith('/') && !redirect.startsWith('//')) router.push(redirect)
  } catch {
    // 错误提示由 request.js 统一弹出，对话框保持打开
  }
}
</script>

<style scoped>
.login-image {
  width: 100%;
  max-height: 160px;
  margin-top: 16px;
  border-radius: var(--radius);
  object-fit: cover;
}

.login-form {
  margin-top: 20px;
  display: grid;
  gap: 16px;
}

.login-switch {
  margin-top: 18px;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.login-switch button {
  padding: 4px;
  border: 0;
  background: none;
  color: var(--accent);
}

.login-switch button:hover {
  text-decoration: underline;
}
</style>
