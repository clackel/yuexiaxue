<template>
  <ul v-if="tags.length" class="tags" aria-label="标签">
    <li v-for="tag in tags" :key="tag">
      <RouterLink :to="{ path: '/', query: { tag } }">{{ tag }}</RouterLink>
    </li>
  </ul>
</template>

<script setup>
defineProps({ tags: { type: Array, default: () => [] } })
</script>

<style scoped>
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tags a {
  padding: 2px 10px;
  border-radius: 6px;
  display: inline-block;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: var(--text-xs);
}

.tags a:hover {
  background: var(--accent);
  color: var(--accent-ink);
}
</style>
