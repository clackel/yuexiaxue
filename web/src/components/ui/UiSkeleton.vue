<template>
  <div class="skeleton" role="status">
    <span class="sr-only">加载中</span>
    <i v-for="line in lines" :key="line" :style="{ width: line === lines ? '55%' : '100%' }" />
  </div>
</template>

<script setup>
defineProps({ lines: { type: Number, default: 4 } })
</script>

<style scoped>
.skeleton {
  display: grid;
  gap: 14px;
}

.skeleton i {
  height: 16px;
  border-radius: 6px;
  background: var(--surface-2);
  animation: skeleton-pulse 1.4s ease-in-out infinite alternate;
}

@keyframes skeleton-pulse {
  to {
    opacity: 0.45;
  }
}
</style>
