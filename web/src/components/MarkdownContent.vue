<template>
  <div class="prose" @click="open" @keydown.enter="open" @keydown.space="open" v-html="html" />
</template>

<script setup>
import { computed } from 'vue'
import { renderMarkdown } from '../utils/markdown'

const props = defineProps({
  source: { type: String, default: '' },
  // [{ url, width, height }]，用于提前占位
  images: { type: Array, default: () => [] },
})

const emit = defineEmits(['open-image'])

// renderMarkdown 的输出已经过 DOMPurify 过滤，因此可以安全地交给 v-html（见 eslint.config.js）
const html = computed(() => renderMarkdown(props.source, { images: props.images }))

const open = (event) => {
  const number = event.target.dataset?.image
  if (number === undefined) return
  event.preventDefault()
  emit('open-image', Number(number))
}
</script>
