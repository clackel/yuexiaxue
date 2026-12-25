<template>
  <div class="empty">
    <img v-if="image" :src="image" alt="" class="empty-image" />
    <MoonMark v-else :size="56" />
    <component :is="heading ? 'h1' : 'p'">{{ text }}</component>
    <slot />
  </div>
</template>

<script setup>
import MoonMark from '../MoonMark.vue'

defineProps({
  text: { type: String, required: true },
  image: { type: String, default: '' },
  // 整页只有这句话时作为页面标题
  heading: { type: Boolean, default: false },
})
</script>

<style scoped>
.empty {
  padding: 64px 16px;
  display: grid;
  justify-items: center;
  gap: 16px;
  color: var(--ink-2);
  text-align: center;
}

h1 {
  font-size: inherit;
  font-weight: inherit;
}

.empty-image {
  max-height: 220px;
}
</style>
