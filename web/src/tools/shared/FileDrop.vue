<template>
  <label
    class="drop"
    :class="{ over }"
    @dragover.prevent="over = true"
    @dragleave="over = false"
    @drop.prevent="onDrop"
  >
    <input ref="input" type="file" accept="image/*" :multiple="multiple" class="sr-only" @change="onChange" />
    <ImagePlus :size="28" aria-hidden="true" />
    <b>{{ text }}</b>
    <span class="meta">也可以拖进来，或者直接粘贴。图片只在你的浏览器里处理，不会上传。</span>
  </label>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ImagePlus } from '@lucide/vue'

const props = defineProps({
  text: { type: String, default: '选择图片' },
  multiple: { type: Boolean, default: false },
})
const emit = defineEmits(['files'])

const input = ref(null)
const over = ref(false)

const accept = (list) => {
  const files = [...(list || [])].filter((file) => file.type.startsWith('image/'))
  if (files.length) emit('files', props.multiple ? files : files.slice(0, 1))
}
const onChange = () => {
  accept(input.value.files)
  // 清空后，再选同一张图也会触发
  input.value.value = ''
}
const onDrop = (event) => {
  over.value = false
  accept(event.dataTransfer.files)
}
const onPaste = (event) => accept(event.clipboardData?.files)

onMounted(() => window.addEventListener('paste', onPaste))
onBeforeUnmount(() => window.removeEventListener('paste', onPaste))
</script>

<style scoped>
.drop {
  padding: 40px 20px;
  border: 1.5px dashed var(--line-strong);
  border-radius: var(--radius);
  display: grid;
  justify-items: center;
  gap: 8px;
  background: var(--surface);
  text-align: center;
  cursor: pointer;
}

.drop svg {
  color: var(--accent);
}

.drop b {
  font-weight: 600;
}

.drop:hover,
.drop.over {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.drop:has(:focus-visible) {
  border-radius: var(--radius);
  box-shadow: var(--focus);
}
</style>
