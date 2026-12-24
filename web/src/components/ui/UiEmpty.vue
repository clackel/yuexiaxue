<template>
  <div class="empty">
    <img v-if="image" :src="image" alt="" class="empty-image" />
    <MoonMark v-else :size="56" />
    <p>{{ text }}</p>
    <slot />
  </div>
</template>

<script setup>
import MoonMark from '../MoonMark.vue'

defineProps({
  text: { type: String, required: true },
  image: { type: String, default: '' },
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

.empty-image {
  max-height: 220px;
}
</style>
