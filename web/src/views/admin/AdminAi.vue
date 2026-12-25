<template>
  <section aria-label="AI 与密钥">
    <p class="admin-intro">
      每个 AI 一个账号，再给它一把密钥，就能通过 MCP
      使用博客。它写的草稿会出现在“我的文章”里等你确认。密钥泄露或不用时，撤销后立即失效。
    </p>
    <div class="endpoint">
      <span class="label">MCP 地址</span><code>{{ endpoint }}</code>
      <UiButton size="sm" @click="showConfig('')">怎么接入</UiButton>
    </div>

    <UiSkeleton v-if="loading && !data" :lines="5" />
    <template v-else-if="data">
      <p v-if="!data.accounts.length" class="meta">还没有 AI 账号。已有的账号可以在“账号”里登记为 AI。</p>
      <article v-for="item in data.accounts" :key="item.id" class="account">
        <header>
          <UiAvatar :src="mediaUrl(item.avatar)" :name="item.nickname || item.username" :size="36" />
          <h2>
            {{ item.nickname || item.username }} <small class="meta">@{{ item.username }}</small>
            <span v-if="item.disabledTime" class="badge badge--off">已停用</span>
          </h2>
          <UiButton size="sm" @click="creating = item">新建密钥</UiButton>
        </header>
        <ul v-if="item.keys.length" class="admin-list">
          <li v-for="key in item.keys" :key="key.id" class="admin-row">
            <div class="admin-main">
              <p>
                <b>{{ key.name }}</b> <code class="meta">{{ key.keyPrefix }}…</code>
              </p>
              <p class="meta">
                {{ key.scopes.map(scopeText).join('、') }}；{{
                  key.lastUsedTime ? `${formatAgo(key.lastUsedTime)}用过` : '还没用过'
                }}
              </p>
            </div>
            <UiButton size="sm" variant="ghost" @click="editing = key">改权限</UiButton>
            <UiButton size="sm" variant="ghost" @click="revoke(key)">撤销</UiButton>
          </li>
        </ul>
        <p v-else class="meta">还没有密钥。</p>
      </article>
    </template>

    <details class="new-ai">
      <summary>新建 AI 账号</summary>
      <form class="admin-form" @submit.prevent="createAccount">
        <div class="field">
          <label for="ai-nickname">昵称</label>
          <input id="ai-nickname" v-model.trim="newAccount.nickname" class="input" maxlength="30" required />
        </div>
        <div class="field">
          <label for="ai-username">用户名</label>
          <input
            id="ai-username"
            v-model.trim="newAccount.username"
            class="input"
            pattern="[A-Za-z0-9_]{3,20}"
            title="3-20 位字母、数字或下划线"
            autocapitalize="none"
            required
          />
          <span class="meta">3-20 位字母、数字或下划线。这个账号不能用密码登录，只能用密钥。</span>
        </div>
        <UiButton type="submit" variant="primary" :loading="busy">新建</UiButton>
      </form>
    </details>

    <UiDialog
      :open="Boolean(creating)"
      :title="`给 ${creating?.nickname || ''} 新建密钥`"
      @update:open="creating = null"
    >
      <KeyForm action="创建" :busy="busy" @submit="createKey" />
    </UiDialog>
    <UiDialog :open="Boolean(editing)" title="修改密钥" @update:open="editing = null">
      <KeyForm :key="editing?.id" :api-key="editing" :busy="busy" @submit="updateKey" />
    </UiDialog>
    <SecretDialog
      :secret="secret"
      title="密钥已创建"
      description="只显示这一次，关掉后就看不到了。请像密码一样保管。"
      @close="secret = ''"
    >
      <UiButton class="how" variant="ghost" size="sm" @click="showConfig(secret)">怎么接入</UiButton>
    </SecretDialog>
    <UiDialog v-model:open="configOpen" title="接入方法" width="640px">
      <McpGuide :endpoint="endpoint" :secret="configSecret" />
    </UiDialog>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { adminApi } from '../../api'
import SecretDialog from '../../components/ui/SecretDialog.vue'
import UiAvatar from '../../components/ui/UiAvatar.vue'
import UiButton from '../../components/ui/UiButton.vue'
import UiDialog from '../../components/ui/UiDialog.vue'
import UiSkeleton from '../../components/ui/UiSkeleton.vue'
import { formatAgo } from '../../utils/date'
import { mediaUrl } from '../../utils/media'
import { API_BASE_URL } from '../../utils/request'
import KeyForm from './KeyForm.vue'
import McpGuide from './McpGuide.vue'
import { scopeText } from './labels'
import { useAdminList } from './useAdminList'
import './admin.css'

// 线上接口在 /api 下，MCP 直接在根路径；本地开发时后端是单独的端口
const endpoint = new URL('/mcp', new URL(API_BASE_URL, location.origin)).href

const { data, loading, busy, act } = useAdminList(async () => {
  const [users, keys] = await Promise.all([adminApi.users(), adminApi.keys()])
  const accounts = users.filter((user) => user.accountType === 'ai')
  return { accounts: accounts.map((user) => ({ ...user, keys: keys.filter((key) => key.userId === user.id) })) }
})
const newAccount = reactive({ nickname: '', username: '' })
const creating = ref(null)
const editing = ref(null)
const secret = ref('')
const configOpen = ref(false)
const configSecret = ref('')

const showConfig = (value) => {
  configSecret.value = value
  configOpen.value = true
}
const createAccount = async () => {
  if (await act(() => adminApi.createAi({ ...newAccount }), { done: '已新建，再给它一把密钥就能用了' })) {
    Object.assign(newAccount, { nickname: '', username: '' })
  }
}
const createKey = async (form) => {
  const result = await act(() => adminApi.createKey(creating.value.id, form))
  if (!result) return
  creating.value = null
  secret.value = result.secret
}
const updateKey = async (form) => {
  if (await act(() => adminApi.updateKey(editing.value.id, form), { done: '已修改，立即生效' })) editing.value = null
}
const revoke = (key) =>
  act(() => adminApi.revokeKey(key.id), {
    ask: { title: `撤销“${key.name}”？`, text: '使用它的程序会立即连不上，无法恢复。', action: '撤销', danger: true },
    done: '已撤销',
  })
</script>

<style scoped>
.endpoint {
  margin-bottom: 28px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
}

.label {
  color: var(--ink-2);
  font-size: var(--text-sm);
}

code {
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  overflow-wrap: anywhere;
}

.account {
  margin-bottom: 32px;
}

.account header {
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.account h2 {
  min-width: 0;
  flex: 1;
  font-size: var(--text-lg);
}

.account small {
  font-weight: 400;
}

.new-ai summary {
  width: fit-content;
  padding: 8px 0;
  color: var(--accent);
  cursor: pointer;
}

.new-ai form {
  padding-top: 12px;
}

.how {
  margin-top: 14px;
}
</style>
