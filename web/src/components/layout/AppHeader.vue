<template>
  <header class="header">
    <div class="page header-row">
      <RouterLink class="logo" to="/" aria-label="月下雪首页">
        <MoonMark :size="26" />
        <span>月下雪</span>
      </RouterLink>

      <nav class="nav" aria-label="主导航">
        <RouterLink v-for="item in links" :key="item.to" :to="item.to" :class="{ active: isActive(item) }">
          {{ item.text }}
        </RouterLink>
      </nav>

      <div class="tools">
        <RouterLink class="tool" to="/search" aria-label="搜索"><Search :size="20" aria-hidden="true" /></RouterLink>

        <UiMenu>
          <template #trigger>
            <button class="tool wide-only" type="button" aria-label="外观">
              <Moon v-if="effectiveTheme === 'dark'" :size="20" aria-hidden="true" />
              <Sun v-else :size="20" aria-hidden="true" />
            </button>
          </template>
          <AppearanceItems />
        </UiMenu>

        <RouterLink v-if="token" class="tool" to="/notifications" :aria-label="noticeLabel">
          <Bell :size="20" aria-hidden="true" />
          <span v-if="unreadCount" class="badge" aria-hidden="true">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
        </RouterLink>

        <UiMenu v-if="token">
          <template #trigger>
            <button class="tool" type="button" aria-label="我的菜单">
              <UiAvatar :src="userInfo?.avatar || ''" :name="userName" :size="32" />
            </button>
          </template>
          <DropdownMenuItem
            v-for="item in accountLinks"
            :key="item.to"
            class="menu-item"
            @select="router.push(item.to)"
          >
            <component :is="item.icon" :size="18" aria-hidden="true" />{{ item.text }}
          </DropdownMenuItem>
          <div class="menu-line" />
          <DropdownMenuItem class="menu-item" @select="logout">
            <LogOut :size="18" aria-hidden="true" />退出登录
          </DropdownMenuItem>
        </UiMenu>
        <UiButton v-else class="login" variant="primary" size="sm" @click="openAuth('login', route.fullPath)"
          >登录</UiButton
        >

        <UiMenu>
          <template #trigger>
            <button class="tool narrow-only" type="button" aria-label="菜单">
              <Menu :size="22" aria-hidden="true" />
            </button>
          </template>
          <DropdownMenuItem v-for="item in links" :key="item.to" class="menu-item" @select="router.push(item.to)">
            {{ item.text }}
          </DropdownMenuItem>
          <div class="menu-line" />
          <AppearanceItems />
        </UiMenu>
      </div>
    </div>
  </header>
</template>

<script setup>
import { computed } from 'vue'
import {
  Bell,
  Bookmark,
  LogOut,
  Menu,
  Moon,
  NotebookPen,
  PenLine,
  Search,
  Settings,
  Sun,
  User,
  Users,
  Wrench,
} from '@lucide/vue'
import { DropdownMenuItem } from 'reka-ui'
import { useRoute, useRouter } from 'vue-router'
import MoonMark from '../MoonMark.vue'
import UiAvatar from '../ui/UiAvatar.vue'
import UiButton from '../ui/UiButton.vue'
import UiMenu from '../ui/UiMenu.vue'
import AppearanceItems from './AppearanceItems.vue'
import { useNotifications } from '../../composables/useNotifications'
import { useTheme } from '../../composables/useTheme'
import { useUser } from '../../composables/useUser'

const route = useRoute()
const router = useRouter()
const { token, userInfo, isAdmin, openAuth, doLogout } = useUser()
const { effectiveTheme } = useTheme()
const { unreadCount } = useNotifications()

const links = [
  { to: '/', text: '文章', match: /^\/($|articles\/)/ },
  { to: '/gallery', text: '画廊', match: /^\/gallery/ },
  { to: '/archive', text: '归档', match: /^\/archive/ },
  { to: '/tools', text: '小工具', match: /^\/tools/ },
]
const isActive = (item) => item.match.test(route.path)

const userName = computed(() => userInfo.value?.nickname || userInfo.value?.username || '')
const noticeLabel = computed(() => (unreadCount.value ? `${unreadCount.value} 条未读通知` : '通知'))
const accountLinks = computed(() => [
  { to: '/editor', text: '写文章', icon: PenLine },
  { to: '/my', text: '我的文章', icon: NotebookPen },
  { to: '/bookmarks', text: '我的收藏', icon: Bookmark },
  { to: '/following', text: '关注的人', icon: Users },
  { to: `/users/${userInfo.value?.id}`, text: '我的主页', icon: User },
  { to: '/settings', text: '设置', icon: Settings },
  ...(isAdmin.value ? [{ to: '/admin', text: '管理', icon: Wrench }] : []),
])

const logout = () => {
  doLogout()
  router.push('/')
}
</script>

<style scoped>
.header {
  position: sticky;
  z-index: 40;
  top: 0;
  background: var(--bg);
}

.header-row {
  height: var(--nav-height);
  display: flex;
  align-items: center;
  gap: 32px;
}

.logo {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.nav {
  display: flex;
  gap: 4px;
}

.nav a {
  padding: 6px 12px;
  border-radius: var(--radius-sm);
  color: var(--ink-2);
  font-size: 15px;
}

.nav a:hover {
  color: var(--ink);
}

.nav a.active {
  color: var(--ink);
  font-weight: 600;
}

.tools {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 4px;
}

.tool {
  position: relative;
  width: 42px;
  height: 42px;
  padding: 0;
  border: 0;
  border-radius: var(--radius-sm);
  display: grid;
  place-items: center;
  background: transparent;
  color: var(--ink-2);
}

.tool:hover {
  background: var(--surface-2);
  color: var(--ink);
}

.badge {
  position: absolute;
  top: 3px;
  right: 2px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  background: var(--danger);
  color: var(--bg);
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

.login {
  margin-left: 8px;
}

.narrow-only {
  display: none;
}

@media (max-width: 760px) {
  .header-row {
    gap: 12px;
  }

  .nav,
  .wide-only {
    display: none;
  }

  .narrow-only {
    display: grid;
  }
}
</style>
