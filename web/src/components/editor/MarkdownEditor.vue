<template>
  <div class="editor" :class="[`show-${panel}`, { over }]">
    <div class="bar">
      <div class="bar-tools" role="toolbar" aria-label="格式">
        <button v-for="tool in tools" :key="tool.name" type="button" :title="tool.name" @click="tool.run()">
          <component :is="tool.icon" :size="18" aria-hidden="true" /><span class="sr-only">{{ tool.name }}</span>
        </button>
        <button type="button" title="插入图片，也可以直接粘贴或拖进来" @click="picker.click()">
          <ImagePlus :size="18" aria-hidden="true" /><span class="bar-text">图片</span>
        </button>
        <input ref="picker" type="file" hidden multiple :accept="IMAGE_ACCEPT" @change="onPick" />
      </div>
      <div class="bar-switch">
        <button type="button" :aria-pressed="panel === 'write'" @click="panel = 'write'">编辑</button>
        <button type="button" :aria-pressed="panel === 'preview'" @click="panel = 'preview'">预览</button>
      </div>
    </div>

    <div class="panes">
      <textarea
        ref="area"
        v-model="content"
        class="write"
        aria-label="正文，使用 Markdown"
        :maxlength="ARTICLE_CONTENT_LIMIT"
        placeholder="写点什么……图片可以直接粘贴或拖进来"
        @keydown="onKeydown"
        @paste="onPaste"
        @dragover="onDragOver"
        @dragleave="over = false"
        @drop="onDrop"
        @scroll.passive="syncScroll"
      />
      <div ref="preview" class="preview" tabindex="0" aria-label="预览">
        <MarkdownContent v-if="previewSource.trim()" :source="previewSource" />
        <p v-else class="meta">这里会显示发布后的样子</p>
      </div>
    </div>

    <ul v-if="uploads.length" class="uploads" role="status">
      <li v-for="item in uploads" :key="item.number">
        <span>{{ item.name }}</span>
        <progress :value="item.progress" max="1">{{ Math.round(item.progress * 100) }}%</progress>
      </li>
    </ul>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { Bold, Heading2, ImagePlus, Link, List, Quote } from '@lucide/vue'
import { ARTICLE_CONTENT_LIMIT } from '../../utils/articleValidation'
import {
  blockAt,
  insertLink,
  prefixLines,
  uploadPlaceholder,
  withoutPlaceholders,
  wrapSelection,
} from '../../utils/markdownEdit'
import { imageAlt, IMAGE_ACCEPT, isImage, uploadImage } from '../../utils/upload'
import MarkdownContent from '../MarkdownContent.vue'
import { toast } from '../ui/toast'

const content = defineModel({ type: String, required: true })
const area = ref(null)
const preview = ref(null)
const picker = ref(null)
const panel = ref('write')
const over = ref(false)
const uploads = reactive([])
let nextUpload = 1

const previewSource = computed(() => withoutPlaceholders(content.value))
const uploading = computed(() => uploads.length > 0)
defineExpose({ uploading })

/** 替换一段文字并选中结果。execCommand 虽然过时，但只有它能保留撤销记录 */
const apply = (edit) => {
  const element = area.value
  element.focus()
  element.setSelectionRange(edit.from, edit.to)
  if (!document.execCommand('insertText', false, edit.text)) {
    element.setRangeText(edit.text, edit.from, edit.to, 'end')
    content.value = element.value
  }
  element.setSelectionRange(edit.start, edit.end)
}
const edit = (change, ...options) => {
  panel.value = 'write'
  const { value, selectionStart, selectionEnd } = area.value
  apply(change(value, selectionStart, selectionEnd, ...options))
}

const tools = [
  { name: '粗体', icon: Bold, run: () => edit(wrapSelection, '**', '粗体') },
  { name: '小标题', icon: Heading2, run: () => edit(prefixLines, '## ') },
  { name: '引用', icon: Quote, run: () => edit(prefixLines, '> ') },
  { name: '列表', icon: List, run: () => edit(prefixLines, '- ') },
  { name: '链接', icon: Link, run: () => edit(insertLink) },
]

const onKeydown = (event) => {
  if (!(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return
  const tool = { b: tools[0], k: tools[4] }[event.key.toLowerCase()]
  if (!tool) return
  event.preventDefault()
  tool.run()
}

/** 先插入占位，传完再换成图片；期间可以继续写 */
const uploadAll = async (files) => {
  const images = [...files].filter(isImage)
  if (images.length < files.length) toast.error('仅支持 JPG、PNG、GIF 或 WebP 图片')
  if (!images.length) return
  const queue = images.map((file) => ({ file, number: nextUpload++, name: file.name || '图片', progress: 0 }))
  edit(blockAt, queue.map((item) => uploadPlaceholder(item.number)).join('\n\n'))
  uploads.push(...queue)
  // 服务器上行带宽小，一张一张传
  for (const { number } of queue) {
    const item = uploads.find((upload) => upload.number === number)
    let markdown = ''
    try {
      const url = await uploadImage(item.file, (progress) => (item.progress = progress))
      markdown = `![${imageAlt(item.file.name)}](${url})`
    } catch (error) {
      toast.error(`${item.name}：${error.message}`)
    }
    replacePlaceholder(number, markdown)
    uploads.splice(uploads.indexOf(item), 1)
  }
}

const replacePlaceholder = (number, markdown) => {
  const mark = uploadPlaceholder(number)
  const element = area.value
  const at = content.value.indexOf(mark)
  if (at < 0) return
  if (element) {
    element.setRangeText(markdown, at, at + mark.length, 'preserve')
    content.value = element.value
  } else {
    content.value = content.value.replace(mark, markdown)
  }
}

const hasFiles = (transfer) => [...(transfer?.types || [])].includes('Files')
const onPick = () => {
  uploadAll(picker.value.files)
  picker.value.value = ''
}
const onPaste = (event) => {
  // 从表格软件复制时会同时带一张截图，这时用户要的是文字
  if (!event.clipboardData.files.length || event.clipboardData.types.includes('text/plain')) return
  event.preventDefault()
  uploadAll(event.clipboardData.files)
}
const onDragOver = (event) => {
  if (!hasFiles(event.dataTransfer)) return
  event.preventDefault()
  over.value = true
}
const onDrop = (event) => {
  over.value = false
  if (!hasFiles(event.dataTransfer)) return
  event.preventDefault()
  uploadAll(event.dataTransfer.files)
}

const syncScroll = () => {
  const { scrollTop, scrollHeight, clientHeight } = area.value
  const ratio = scrollTop / Math.max(scrollHeight - clientHeight, 1)
  preview.value.scrollTop = ratio * (preview.value.scrollHeight - preview.value.clientHeight)
}
</script>

<style scoped>
.editor {
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  overflow: hidden;
  background: var(--surface);
}

.editor:focus-within,
.editor.over {
  border-color: var(--accent);
}

.editor.over {
  box-shadow: 0 0 0 3px var(--accent-soft);
}

.bar {
  min-height: 46px;
  padding: 4px 8px;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.bar-tools {
  display: flex;
}

.bar button {
  min-width: 38px;
  height: 38px;
  padding: 0 9px;
  border: 0;
  border-radius: var(--radius-sm);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  background: none;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.bar button:hover {
  background: var(--surface-2);
  color: var(--ink);
}

.bar button[aria-pressed='true'] {
  background: var(--accent-soft);
  color: var(--accent);
}

.bar-switch {
  display: none;
}

.panes {
  height: clamp(420px, calc(100dvh - 330px), 900px);
  display: grid;
  grid-template-columns: 1fr 1fr;
}

.write,
.preview {
  min-width: 0;
  height: 100%;
  padding: 20px 22px;
  overflow-y: auto;
}

.write {
  border: 0;
  border-right: 1px solid var(--line);
  background: none;
  font-size: 16px;
  line-height: 1.85;
  resize: none;
}

.write:focus-visible,
.preview:focus-visible {
  border-radius: 0;
  box-shadow: none;
}

.uploads {
  padding: 10px 16px;
  border-top: 1px solid var(--line);
  display: grid;
  gap: 6px;
  font-size: var(--text-sm);
}

.uploads li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.uploads span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

progress {
  width: 160px;
  accent-color: var(--accent);
}

@media (max-width: 900px) {
  .bar-switch {
    display: flex;
  }

  .panes {
    height: clamp(320px, 58dvh, 700px);
    grid-template-columns: 1fr;
  }

  .show-write .preview,
  .show-preview .write {
    display: none;
  }

  .write {
    padding: 16px;
    border-right: 0;
  }

  .bar-text {
    display: none;
  }
}
</style>
