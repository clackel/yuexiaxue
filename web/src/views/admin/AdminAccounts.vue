<template>
  <section aria-label="账号">
    <UiSkeleton v-if="loading && !data" :lines="5" />
    <ul v-else-if="data" class="admin-list">
      <li v-for="user in data" :key="user.id" class="admin-row">
        <UiAvatar :src="mediaUrl(user.avatar)" :name="user.nickname || user.username" :size="40" />
        <div class="admin-main">
          <p>
            <RouterLink :to="`/users/${user.id}`"
              ><b>{{ user.nickname || user.username }}</b></RouterLink
            >
            <span class="meta">@{{ user.username }}</span>
            <span v-if="user.admin" class="badge">站长</span>
            <span v-if="user.accountType === 'ai'" class="badge">AI</span>
            <span v-if="user.disabledTime" class="badge badge--off">已停用</span>
          </p>
          <p class="meta">
            {{ user.articleCount || 0 }} 篇文章，{{ formatDate(user.createTime) }}加入<template
              v-if="user.lastLoginTime"
              >，{{ formatAgo(user.lastLoginTime) }}登录过</template
            >
          </p>
        </div>
        <UiMenu>
          <template #trigger>
            <button class="more" type="button" :aria-label="`${user.nickname || user.username} 的操作`">
              <Ellipsis :size="20" aria-hidden="true" />
            </button>
          </template>
          <DropdownMenuItem class="menu-item" @select="createReset(user)">生成重置密码链接</DropdownMenuItem>
          <template v-if="!user.admin">
            <DropdownMenuItem v-if="user.accountType !== 'ai'" class="menu-item" @select="markAi(user)">
              登记为我的 AI
            </DropdownMenuItem>
            <DropdownMenuItem v-else class="menu-item" @select="unmarkAi(user)">改回普通账号</DropdownMenuItem>
            <DropdownMenuItem v-if="user.disabledTime" class="menu-item" @select="enable(user)">
              恢复账号
            </DropdownMenuItem>
            <DropdownMenuItem v-else class="menu-item" @select="disable(user)">停用账号</DropdownMenuItem>
          </template>
        </UiMenu>
      </li>
    </ul>

    <SecretDialog
      :secret="resetLink"
      title="重置密码链接"
      :description="`发给 ${resetFor}，${resetHours} 小时内有效，只能用一次。以前生成的链接已经失效。`"
      @close="resetLink = ''"
    />
  </section>
</template>

<script setup>
import { ref } from 'vue'
import { Ellipsis } from '@lucide/vue'
import { DropdownMenuItem } from 'reka-ui'
import { adminApi } from '../../api'
import SecretDialog from '../../components/ui/SecretDialog.vue'
import UiAvatar from '../../components/ui/UiAvatar.vue'
import UiMenu from '../../components/ui/UiMenu.vue'
import UiSkeleton from '../../components/ui/UiSkeleton.vue'
import { formatAgo, formatDate } from '../../utils/date'
import { mediaUrl } from '../../utils/media'
import { useAdminList } from './useAdminList'
import './admin.css'

const { data, loading, act } = useAdminList(adminApi.users)
const resetLink = ref('')
const resetFor = ref('')
const resetHours = ref(24)
const nameOf = (user) => user.nickname || user.username

const createReset = async (user) => {
  const result = await act(() => adminApi.resetLink(user.id))
  if (!result) return
  resetFor.value = nameOf(user)
  resetHours.value = result.hours
  resetLink.value = `${location.origin}/reset#${result.token}`
}
const markAi = (user) =>
  act(() => adminApi.markAi(user.id), {
    ask: {
      title: `把 ${nameOf(user)} 登记为你的 AI？`,
      text: '它写的草稿你可以查看、修改和发布，还可以给它创建密钥。登录方式和现有文章不变，读者看不到这个标记。',
      action: '登记',
    },
    done: '已登记',
  })
const unmarkAi = (user) =>
  act(() => adminApi.unmarkAi(user.id), {
    ask: { title: `把 ${nameOf(user)} 改回普通账号？`, text: '你将不能再查看它的草稿。', action: '改回' },
    done: '已改回普通账号',
  })
const disable = (user) =>
  act(() => adminApi.disableUser(user.id), {
    ask: {
      title: `停用 ${nameOf(user)}？`,
      text: '登录和密钥会立即失效，已发布的文章和评论不受影响。之后可以恢复。',
      action: '停用',
      danger: true,
    },
    done: '已停用',
  })
const enable = (user) => act(() => adminApi.enableUser(user.id), { done: '已恢复' })
</script>

<style scoped>
.more {
  width: 42px;
  height: 42px;
  border: 0;
  border-radius: var(--radius-sm);
  display: grid;
  place-items: center;
  background: none;
  color: var(--ink-2);
}

.more:hover {
  background: var(--surface-2);
}
</style>
