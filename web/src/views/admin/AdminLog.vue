<template>
  <section aria-label="操作记录">
    <p class="admin-intro">管理操作，以及 AI 通过密钥做的修改。</p>
    <UiSkeleton v-if="loading && !data" :lines="6" />
    <p v-else-if="data && !data.items.length" class="meta">还没有记录。</p>
    <template v-else-if="data">
      <ul class="admin-list">
        <li v-for="item in data.items" :key="item.id" class="admin-row">
          <div class="admin-main">
            <p>
              <b>{{ item.actorNickname || '已注销用户' }}</b> {{ actionText(item.action) }}
              <RouterLink v-if="item.targetType === 'article' && !isGone(item)" :to="`/articles/${item.targetId}`">{{
                item.detail || `#${item.targetId}`
              }}</RouterLink>
              <template v-else>{{ item.detail }}</template>
            </p>
            <p v-if="item.apiKeyId" class="meta">密钥：{{ item.apiKeyName || '已删除' }}</p>
          </div>
          <time class="meta" :datetime="item.createTime">{{ formatDateTime(item.createTime) }}</time>
        </li>
      </ul>
      <UiPagination :page="page" :total-pages="data.totalPages" :link="(value) => ({ query: { page: value } })" />
    </template>
  </section>
</template>

<script setup>
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { adminApi } from '../../api'
import UiPagination from '../../components/ui/UiPagination.vue'
import UiSkeleton from '../../components/ui/UiSkeleton.vue'
import { useAsync } from '../../composables/useAsync'
import { formatDateTime } from '../../utils/date'
import { actionText } from './labels'
import './admin.css'

const route = useRoute()
const page = computed(() => Math.max(Number.parseInt(route.query.page, 10) || 1, 1))
const { data, loading, reload } = useAsync(adminApi.audit)
const isGone = (item) => ['article.delete', 'article.remove'].includes(item.action)

watch(page, (value) => reload({ page: value }), { immediate: true })
</script>
