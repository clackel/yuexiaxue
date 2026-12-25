<template>
  <nav v-if="totalPages > 1" class="pagination" aria-label="分页">
    <RouterLink v-if="page > 1" :to="link(page - 1)" rel="prev"
      ><ChevronLeft :size="18" aria-hidden="true" />上一页</RouterLink
    >
    <span class="meta">第 {{ page }} 页，共 {{ totalPages }} 页</span>
    <RouterLink v-if="page < totalPages" :to="link(page + 1)" rel="next">
      下一页<ChevronRight :size="18" aria-hidden="true" />
    </RouterLink>
  </nav>
</template>

<script setup>
import { ChevronLeft, ChevronRight } from '@lucide/vue'

defineProps({
  page: { type: Number, required: true },
  totalPages: { type: Number, required: true },
  // 页码 -> 路由地址，保留当前的筛选条件
  link: { type: Function, required: true },
})
</script>

<style scoped>
.pagination {
  margin-top: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 20px;
}

.pagination a {
  min-height: 42px;
  padding: 0 14px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  display: inline-flex;
  align-items: center;
  gap: 4px;
  background: var(--surface);
  font-size: 15px;
}

.pagination a:hover {
  border-color: var(--accent);
  color: var(--accent);
}
</style>
