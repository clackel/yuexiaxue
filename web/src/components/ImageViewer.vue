<template>
  <DialogRoot :open="index >= 0" @update:open="!$event && (index = -1)">
    <DialogPortal>
      <DialogOverlay class="viewer-overlay" />
      <DialogContent class="viewer" @keydown.left="step(-1)" @keydown.right="step(1)" @click.self="index = -1">
        <DialogTitle class="sr-only">查看大图</DialogTitle>
        <DialogDescription class="viewer-caption">
          {{ current?.alt || '图片'
          }}<template v-if="images.length > 1">（{{ index + 1 }} / {{ images.length }}）</template>
        </DialogDescription>
        <div class="viewer-stage" @click.self="index = -1">
          <img v-if="current" :key="current.url" :src="mediaUrl(current.url)" :alt="current.alt || ''" />
        </div>
        <slot v-if="current" name="extra" :image="current" />
        <template v-if="images.length > 1">
          <button class="viewer-button prev" type="button" aria-label="上一张" @click="step(-1)">
            <ChevronLeft :size="26" aria-hidden="true" />
          </button>
          <button class="viewer-button next" type="button" aria-label="下一张" @click="step(1)">
            <ChevronRight :size="26" aria-hidden="true" />
          </button>
        </template>
        <DialogClose class="viewer-button close" aria-label="关闭"><X :size="24" aria-hidden="true" /></DialogClose>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>

<script setup>
import { computed } from 'vue'
import { ChevronLeft, ChevronRight, X } from '@lucide/vue'
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import { mediaUrl } from '../utils/media'

const props = defineProps({
  // [{ url, alt }]
  images: { type: Array, default: () => [] },
})

// 当前图片的序号，-1 表示关闭
const index = defineModel({ type: Number, default: -1 })
const current = computed(() => props.images[index.value] || null)

const step = (delta) => {
  const count = props.images.length
  if (count > 1) index.value = (index.value + delta + count) % count
}
</script>

<style>
/* 内容渲染到 body 下，scoped 样式不生效 */
.viewer-overlay {
  position: fixed;
  inset: 0;
  z-index: 70;
  background: rgb(8 12 28 / 0.92);
}

.viewer {
  position: fixed;
  inset: 0;
  z-index: 71;
  padding: 56px 16px 20px;
  display: grid;
  grid-template-rows: minmax(0, 1fr) auto auto;
  gap: 12px;
  color: #e8ecf8;
}

.viewer:focus-visible {
  box-shadow: none;
}

.viewer-stage {
  grid-row: 1;
  min-height: 0;
  overflow: auto;
  display: grid;
  place-items: center;
}

.viewer-stage img {
  max-width: 100%;
  max-height: calc(100dvh - 130px);
  border-radius: 6px;
}

.viewer-caption {
  grid-row: 2;
  margin: 0;
  font-size: 14px;
  text-align: center;
}

.viewer-button {
  position: absolute;
  width: 44px;
  height: 44px;
  border: 0;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: rgb(255 255 255 / 0.14);
  color: #fff;
}

.viewer-button:hover {
  background: rgb(255 255 255 / 0.26);
}

.viewer-button.close {
  top: 8px;
  right: 12px;
}

.viewer-button.prev,
.viewer-button.next {
  top: 50%;
  transform: translateY(-50%);
}

.viewer-button.prev {
  left: 12px;
}

.viewer-button.next {
  right: 12px;
}
</style>
