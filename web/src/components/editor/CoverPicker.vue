<template>
  <fieldset class="covers">
    <legend class="label">封面</legend>
    <label class="cover auto">
      <input v-model="cover" type="radio" name="cover" value="" />
      <span>{{ choices.length ? '自动（正文第一张）' : '自动（正文没有图时不显示）' }}</span>
    </label>
    <label v-for="(url, index) in choices" :key="url" class="cover">
      <input v-model="cover" type="radio" name="cover" :value="url" />
      <img :src="thumbUrl(url, 480)" :alt="`第 ${index + 1} 张图`" loading="lazy" />
    </label>
    <label class="cover add" :aria-busy="uploading">
      <input ref="file" class="sr-only" type="file" :accept="IMAGE_ACCEPT" :disabled="uploading" @change="upload" />
      <ImagePlus :size="20" aria-hidden="true" />{{ uploading ? '正在上传' : '另外上传' }}
    </label>
  </fieldset>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ImagePlus } from '@lucide/vue'
import { markdownImages } from '../../utils/markdown'
import { thumbUrl } from '../../utils/media'
import { IMAGE_ACCEPT, uploadImage } from '../../utils/upload'
import { toast } from '../ui/toast'

const props = defineProps({ content: { type: String, default: '' } })
const cover = defineModel({ type: String, default: '' })
const file = ref(null)
const uploading = ref(false)

const choices = computed(() => {
  const inBody = markdownImages(props.content)
    .map((image) => image.url)
    .filter(Boolean)
  return [...new Set(cover.value ? [...inBody, cover.value] : inBody)]
})

const upload = async () => {
  const [picked] = file.value.files
  if (!picked) return
  uploading.value = true
  try {
    cover.value = await uploadImage(picked)
  } catch (error) {
    toast.error(error.message)
  } finally {
    uploading.value = false
    if (file.value) file.value.value = ''
  }
}
</script>

<style scoped>
.covers {
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

legend {
  margin-bottom: 6px;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.cover {
  position: relative;
  height: 76px;
  overflow: hidden;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  display: inline-flex;
  align-items: center;
  gap: 8px;
  background: var(--surface);
  font-size: var(--text-sm);
  cursor: pointer;
}

.cover img {
  width: 114px;
  height: 100%;
  object-fit: cover;
}

.cover:has(img) input {
  position: absolute;
  top: 6px;
  left: 6px;
}

.cover input {
  margin: 0;
  accent-color: var(--accent);
}

.auto,
.add {
  max-width: 190px;
  padding: 0 14px;
}

.cover:hover,
.cover:has(input:checked) {
  border-color: var(--accent);
}

.cover:has(input:checked) {
  box-shadow: 0 0 0 1px var(--accent);
}

.cover:has(input:focus-visible) {
  box-shadow: var(--focus);
}
</style>
