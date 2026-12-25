<template>
  <div class="page">
    <header class="page-head"><h1>管理</h1></header>
    <UiEmpty v-if="!isAdmin" text="这里只有站长能进"><UiButton to="/">回到首页</UiButton></UiEmpty>
    <template v-else>
      <nav class="tabs" aria-label="管理分区">
        <RouterLink v-for="item in sections" :key="item.name" :to="`/admin/${item.name}`">{{ item.text }}</RouterLink>
      </nav>
      <component :is="current.component" />
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import UiButton from '../../components/ui/UiButton.vue'
import UiEmpty from '../../components/ui/UiEmpty.vue'
import { usePageTitle } from '../../composables/usePageTitle'
import { useUser } from '../../composables/useUser'
import AdminAccounts from './AdminAccounts.vue'
import AdminAi from './AdminAi.vue'
import AdminInvites from './AdminInvites.vue'
import AdminLog from './AdminLog.vue'
import AdminLook from './AdminLook.vue'

const sections = [
  { name: 'look', text: '外观', component: AdminLook },
  { name: 'ai', text: 'AI 与密钥', component: AdminAi },
  { name: 'accounts', text: '账号', component: AdminAccounts },
  { name: 'invites', text: '邀请码', component: AdminInvites },
  { name: 'log', text: '操作记录', component: AdminLog },
]

const route = useRoute()
const { isAdmin } = useUser()
const current = computed(() => sections.find((item) => item.name === route.params.section) || sections[0])

usePageTitle(() => `${current.value.text} - 管理`)
</script>

<style scoped>
.tabs {
  margin-bottom: 28px;
  border-bottom: 1px solid var(--line);
  display: flex;
  gap: 4px;
  overflow-x: auto;
}

.tabs a {
  padding: 10px 14px;
  border-bottom: 2px solid transparent;
  color: var(--ink-2);
  font-size: 15px;
  white-space: nowrap;
}

.tabs a:hover {
  color: var(--ink);
}

.tabs a.router-link-active {
  border-color: var(--accent);
  color: var(--ink);
  font-weight: 600;
}
</style>
