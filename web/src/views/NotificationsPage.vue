<template>
  <div class="page notices">
    <header class="page-head notices-head">
      <h1>通知</h1>
      <UiButton v-if="unreadCount" size="sm" :loading="marking" @click="readAll">全部已读</UiButton>
    </header>

    <UiSkeleton v-if="loading && !data" :lines="6" />
    <UiEmpty v-else-if="error" text="没有加载出来"><UiButton @click="load">再试一次</UiButton></UiEmpty>
    <template v-else-if="data">
      <UiEmpty v-if="!data.items.length" :image="mediaUrl(settings.emptyImage)" text="还没有通知" />
      <ul v-else>
        <li v-for="item in data.items" :key="item.id" class="notice" :class="{ unread: !item.read }">
          <UiAvatar :src="mediaUrl(item.actorAvatar)" :name="item.actorNickname || ''" :size="38" />
          <div class="notice-main">
            <component
              :is="notificationLink(item) ? RouterLink : 'span'"
              class="notice-link"
              :to="notificationLink(item) || undefined"
              @click="markRead(item)"
            >
              <b>{{ item.actorNickname || '有人' }}</b> {{ notificationText(item)
              }}<template v-if="item.articleTitle">《{{ item.articleTitle }}》</template>
            </component>
            <p v-if="item.commentContent" class="quote">{{ item.commentContent }}</p>
            <time class="meta" :datetime="item.createTime">{{ formatAgo(item.createTime) }}</time>
          </div>
          <span v-if="!item.read" class="dot"><span class="sr-only">未读</span></span>
        </li>
      </ul>
      <UiPagination :page="page" :total-pages="data.totalPages" :link="(value) => ({ query: { page: value } })" />
    </template>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { notificationApi } from '../api'
import UiAvatar from '../components/ui/UiAvatar.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiPagination from '../components/ui/UiPagination.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { useAsync } from '../composables/useAsync'
import { useNotifications } from '../composables/useNotifications'
import { usePageTitle } from '../composables/usePageTitle'
import { useSite } from '../composables/useSite'
import { formatAgo } from '../utils/date'
import { mediaUrl } from '../utils/media'
import { notificationLink, notificationText } from '../utils/notification'

const route = useRoute()
const { settings } = useSite()
const { unreadCount, refreshUnreadCount } = useNotifications()
const marking = ref(false)
const page = computed(() => Math.max(Number.parseInt(route.query.page, 10) || 1, 1))
const { data, loading, error, reload } = useAsync(notificationApi.page)
const load = () => {
  reload({ page: page.value })
  refreshUnreadCount()
}

const setRead = (match) => {
  data.value = { ...data.value, items: data.value.items.map((item) => (match(item) ? { ...item, read: true } : item)) }
}
const markRead = (item) => {
  if (item.read) return
  setRead((other) => other.id === item.id)
  unreadCount.value = Math.max(unreadCount.value - 1, 0)
  notificationApi.read(item.id).catch(() => {})
}
const readAll = async () => {
  marking.value = true
  try {
    await notificationApi.readAll()
    setRead(() => true)
    unreadCount.value = 0
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    marking.value = false
  }
}

usePageTitle('通知')
watch(page, load, { immediate: true })
</script>

<style scoped>
.notices {
  max-width: 760px;
}

.notices-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.notice {
  position: relative;
  padding: 16px 0;
  border-bottom: 1px solid var(--line);
  display: flex;
  gap: 14px;
}

.notice-main {
  min-width: 0;
  flex: 1;
  color: var(--ink-2);
}

.notice-main b {
  color: var(--ink);
}

a.notice-link::after {
  content: '';
  position: absolute;
  inset: 0;
}

a.notice-link:hover {
  color: var(--accent);
}

.unread .notice-main {
  color: var(--ink);
}

.quote {
  overflow: hidden;
  display: -webkit-box;
  color: var(--ink-2);
  font-size: var(--text-sm);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.dot {
  width: 9px;
  height: 9px;
  margin-top: 9px;
  border-radius: 50%;
  flex: none;
  background: var(--accent);
}
</style>
