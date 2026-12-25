<template>
  <div class="tool">
    <FileDrop text="选择图片，可以一次选多张" multiple @files="add" />

    <div class="options">
      <div class="field">
        <label for="ic-type">格式</label>
        <select id="ic-type" v-model="options.type" class="input">
          <option value="auto">自动，选最小的</option>
          <option v-for="type in types" :key="type" :value="type">{{ FORMATS[type].name }}</option>
        </select>
      </div>
      <div class="field">
        <label for="ic-side">最长边</label>
        <select id="ic-side" v-model.number="options.maxSide" class="input">
          <option :value="0">保持原尺寸</option>
          <option v-for="side in [2560, 1920, 1280, 800, 400]" :key="side" :value="side">{{ side }} 像素</option>
        </select>
      </div>
      <div class="field">
        <label for="ic-quality"
          >画质 {{ options.type === 'image/png' ? '（PNG 无损，不需要调）' : options.quality }}</label
        >
        <input
          id="ic-quality"
          v-model.number="options.quality"
          type="range"
          min="30"
          max="95"
          step="5"
          :disabled="options.type === 'image/png'"
        />
      </div>
    </div>

    <template v-if="items.length">
      <ul class="files">
        <li v-for="item in items" :key="item.id">
          <img :src="item.preview" alt="" />
          <div class="file-text">
            <b>{{ item.result ? outputName(item.file.name, item.result.blob.type) : item.file.name }}</b>
            <span v-if="item.error" class="failed">{{ item.error }}</span>
            <span v-else-if="item.result" class="meta">
              {{ item.result.width }} × {{ item.result.height }}，{{ formatBytes(item.file.size) }} →
              {{ formatBytes(item.result.blob.size) }}
              <template v-if="item.result.kept">（已经够小，保留原图）</template>
              <strong v-else-if="saved(item) > 0">小了 {{ saved(item) }}%</strong>
              <template v-else>（比原图大，可以换成“自动”）</template>
            </span>
            <span v-else class="meta">处理中</span>
          </div>
          <UiButton size="sm" :disabled="!item.result" @click="download(item)">
            <Download :size="16" aria-hidden="true" />下载
          </UiButton>
        </li>
      </ul>
      <div class="files-foot">
        <UiButton variant="ghost" @click="clear">清空</UiButton>
        <UiButton v-if="items.length > 1" variant="primary" :disabled="!allDone" @click="downloadAll"
          >全部下载</UiButton
        >
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Download } from '@lucide/vue'
import UiButton from '../../components/ui/UiButton.vue'
import FileDrop from '../shared/FileDrop.vue'
import { useStored } from '../shared/useStored'
import { convertImage, FORMATS, formatBytes, outputName, supportsWebp } from './convert'

const options = useStored(
  'image-convert',
  { type: 'auto', maxSide: 1920, quality: 80 },
  (value) => value.type === 'auto' || value.type in FORMATS
)
const types = ref(['image/jpeg', 'image/png'])
const items = ref([])
const allDone = computed(() => items.value.every((item) => item.result || item.error))
let nextId = 1
let run = 0

const saved = (item) => Math.round((1 - item.result.blob.size / item.file.size) * 100)

const add = (files) => {
  items.value.push(
    ...files.map((file) => ({ id: nextId++, file, preview: URL.createObjectURL(file), result: null, error: '' }))
  )
  process()
}

// 逐张处理，避免同时解码多张大图占满内存；设置变化后，旧的一轮自动停止
const process = async () => {
  const current = ++run
  const { type, maxSide, quality } = options.value
  for (const item of items.value) {
    if (item.result || item.error) continue
    let result = null
    let error = ''
    try {
      result = await convertImage(item.file, { type, maxSide, quality: quality / 100 })
    } catch (cause) {
      error = cause.message?.startsWith('当前') ? cause.message : '这张图打不开'
    }
    if (current !== run) return
    item.result = result
    item.error = error
  }
}

watch(
  options,
  () => {
    items.value.forEach((item) => Object.assign(item, { result: null, error: '' }))
    process()
  },
  { deep: true }
)

const download = (item) => {
  const url = URL.createObjectURL(item.result.blob)
  const link = document.createElement('a')
  link.href = url
  link.download = outputName(item.file.name, item.result.blob.type)
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 10000)
}

const downloadAll = async () => {
  for (const item of items.value.filter((entry) => entry.result)) {
    download(item)
    // 间隔一下，否则浏览器会拦住连续的下载
    await new Promise((resolve) => setTimeout(resolve, 250))
  }
}

const clear = () => {
  run += 1
  items.value.forEach((item) => URL.revokeObjectURL(item.preview))
  items.value = []
}

supportsWebp().then((supported) => {
  if (supported) types.value = Object.keys(FORMATS)
  else if (options.value.type === 'image/webp') options.value.type = 'auto'
})
onBeforeUnmount(clear)
</script>

<style scoped>
.tool {
  display: grid;
  gap: 24px;
}

.options {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 16px;
}

input[type='range'] {
  width: 100%;
  height: 42px;
  accent-color: var(--accent);
}

.files {
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
}

.files li {
  padding: 12px 16px;
  display: flex;
  align-items: center;
  gap: 14px;
}

.files li + li {
  border-top: 1px solid var(--line);
}

.files img {
  flex: none;
  width: 52px;
  height: 52px;
  border-radius: var(--radius-sm);
  background: var(--surface-2);
  object-fit: cover;
}

.file-text {
  min-width: 0;
  flex: 1;
  display: grid;
}

.file-text b {
  overflow: hidden;
  font-size: 15px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-text strong {
  margin-left: 6px;
  color: var(--accent);
}

.failed {
  color: var(--danger);
  font-size: var(--text-xs);
}

.files-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
