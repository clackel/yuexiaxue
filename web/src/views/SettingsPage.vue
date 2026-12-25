<template>
  <div class="page settings">
    <header class="page-head"><h1>设置</h1></header>

    <section aria-labelledby="profile-title">
      <h2 id="profile-title">个人资料</h2>
      <AvatarField />
      <form class="form" @submit.prevent="saveProfile">
        <div class="field">
          <label for="set-nickname">昵称</label>
          <input
            id="set-nickname"
            v-model.trim="profile.nickname"
            class="input"
            maxlength="30"
            autocomplete="nickname"
          />
        </div>
        <div class="field">
          <label for="set-bio">简介</label>
          <textarea id="set-bio" v-model="profile.bio" class="input" rows="3" maxlength="300" />
        </div>
        <div class="field">
          <label for="set-location">所在地</label>
          <input id="set-location" v-model.trim="profile.location" class="input" maxlength="80" />
        </div>
        <div class="field">
          <label for="set-website">个人网站</label>
          <input id="set-website" v-model.trim="profile.website" class="input" maxlength="170" inputmode="url" />
        </div>
        <p class="meta">以上内容会公开显示在你的主页。</p>
        <UiButton type="submit" variant="primary" :loading="savingProfile">保存资料</UiButton>
      </form>
    </section>

    <section aria-labelledby="password-title">
      <h2 id="password-title">修改密码</h2>
      <form class="form" @submit.prevent="changePassword">
        <input
          class="sr-only"
          type="text"
          autocomplete="username"
          :value="userInfo?.username"
          tabindex="-1"
          readonly
          aria-hidden="true"
        />
        <div class="field">
          <label for="set-old">当前密码</label>
          <input
            id="set-old"
            v-model="password.old"
            class="input"
            type="password"
            autocomplete="current-password"
            required
          />
        </div>
        <div class="field">
          <label for="set-new">新密码</label>
          <input
            id="set-new"
            v-model="password.new"
            class="input"
            type="password"
            autocomplete="new-password"
            minlength="8"
            maxlength="72"
            required
          />
          <span class="meta">至少 8 位，包含字母和数字。修改后其他设备需要重新登录。</span>
        </div>
        <UiButton type="submit" :loading="savingPassword">修改密码</UiButton>
      </form>
    </section>

    <section aria-labelledby="delete-title">
      <h2 id="delete-title">注销账号</h2>
      <p class="hint">注销后不能再登录。已发布的文章和评论会保留，作者显示为“已注销用户”。</p>
      <UiButton variant="danger" @click="deleting = true">注销账号</UiButton>
    </section>

    <UiDialog v-model:open="deleting" title="注销账号" description="这个操作无法撤销。输入密码确认。">
      <form class="form" @submit.prevent="deleteAccount">
        <div class="field">
          <label for="del-password">密码</label>
          <input
            id="del-password"
            v-model="deletePassword"
            class="input"
            type="password"
            autocomplete="current-password"
            required
          />
        </div>
        <UiButton type="submit" variant="danger" :loading="savingDelete">确认注销</UiButton>
      </form>
    </UiDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { userApi } from '../api'
import AvatarField from '../components/AvatarField.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiDialog from '../components/ui/UiDialog.vue'
import { toast } from '../components/ui/toast'
import { usePageTitle } from '../composables/usePageTitle'
import { useUser } from '../composables/useUser'

const router = useRouter()
const { userInfo, saveUser, saveToken, clearSession, refreshMe } = useUser()

const profile = reactive({ nickname: '', bio: '', location: '', website: '' })
const password = reactive({ old: '', new: '' })
const deletePassword = ref('')
const deleting = ref(false)
const savingProfile = ref(false)
const savingPassword = ref(false)
const savingDelete = ref(false)

const run = async (busy, action) => {
  busy.value = true
  try {
    await action()
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    busy.value = false
  }
}

const saveProfile = () =>
  run(savingProfile, async () => {
    // 接口会整体更新资料，页面上没有的性别和生日原样带回
    const { gender, birthday } = userInfo.value
    saveUser(await userApi.updateProfile({ ...profile, gender, birthday }))
    toast.success('资料已保存')
  })

const changePassword = () =>
  run(savingPassword, async () => {
    const { token } = await userApi.changePassword(password.old, password.new)
    saveToken(token)
    Object.assign(password, { old: '', new: '' })
    toast.success('密码已修改')
  })

const deleteAccount = () =>
  run(savingDelete, async () => {
    await userApi.deleteAccount(deletePassword.value)
    deleting.value = false
    clearSession()
    toast.success('账号已注销')
    router.push('/')
  })

usePageTitle('设置')
watch(
  () => userInfo.value?.id,
  () => {
    for (const key of Object.keys(profile)) profile[key] = userInfo.value?.[key] || ''
  },
  { immediate: true }
)
onMounted(async () => {
  const latest = await refreshMe().catch(() => null)
  for (const key of Object.keys(profile)) if (latest && !profile[key]) profile[key] = latest[key] || ''
})
</script>

<style scoped>
.settings {
  max-width: 620px;
}

section {
  padding-bottom: 32px;
  margin-bottom: 32px;
  border-bottom: 1px solid var(--line);
  display: grid;
  justify-items: start;
  gap: 18px;
}

section:last-of-type {
  border: 0;
}

h2 {
  font-size: var(--text-lg);
}

.form {
  width: 100%;
  margin-top: 4px;
  display: grid;
  justify-items: start;
  gap: 16px;
}

.field {
  width: 100%;
}

.hint {
  color: var(--ink-2);
}
</style>
