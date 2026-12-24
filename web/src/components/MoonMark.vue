<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    :aria-hidden="label ? undefined : 'true'"
    :role="label ? 'img' : undefined"
    :aria-label="label || undefined"
  >
    <circle cx="12" cy="12" r="10" fill="var(--moon-dim)" />
    <path :id="id" :d="path" fill="var(--moon-lit)" />
    <clipPath :id="`${id}-clip`"><use :href="`#${id}`" /></clipPath>
    <!-- 月海，只画在亮面上，让满月看起来也是月亮 -->
    <g :clip-path="`url(#${id}-clip)`" fill="var(--moon-mark)" opacity="0.3">
      <ellipse cx="9" cy="8.6" rx="2.9" ry="2.3" />
      <circle cx="14.8" cy="10.6" r="1.9" />
      <ellipse cx="10.6" cy="14.6" rx="1.5" ry="1.9" />
      <circle cx="15.6" cy="16" r="1.1" />
    </g>
  </svg>
</template>

<script setup>
import { computed, useId } from 'vue'
import { moonPath, moonPhase } from '../utils/moonPhase'

const props = defineProps({
  size: { type: Number, default: 26 },
  // 默认是今晚的月亮
  phase: { type: Number, default: () => moonPhase() },
  label: { type: String, default: '' },
})

const id = `moon-${useId()}`
const path = computed(() => moonPath(props.phase, 10, 12))
</script>
