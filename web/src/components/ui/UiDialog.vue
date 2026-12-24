<template>
  <DialogRoot v-model:open="open">
    <DialogPortal>
      <DialogOverlay class="dialog-overlay" />
      <DialogContent class="dialog" :style="{ maxWidth: width }" @open-auto-focus="$emit('open-focus', $event)">
        <header class="dialog-head">
          <DialogTitle as="h2">{{ title }}</DialogTitle>
          <DialogClose class="dialog-close" aria-label="关闭"><X :size="20" aria-hidden="true" /></DialogClose>
        </header>
        <DialogDescription v-if="description" as="p" class="dialog-desc">{{ description }}</DialogDescription>
        <slot />
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>

<script setup>
import { X } from '@lucide/vue'
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'

defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  width: { type: String, default: '420px' },
})

defineEmits(['open-focus'])

const open = defineModel('open', { type: Boolean, default: false })
</script>

<style>
/* 内容渲染到 body 下，scoped 样式不生效 */
.dialog-overlay {
  position: fixed;
  inset: 0;
  z-index: 50;
  background: var(--overlay);
  animation: dialog-fade 0.15s ease;
}

.dialog {
  position: fixed;
  z-index: 51;
  top: 50%;
  left: 50%;
  width: calc(100vw - 32px);
  max-height: calc(100dvh - 32px);
  padding: 24px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-pop);
  transform: translate(-50%, -50%);
  animation: dialog-fade 0.15s ease;
}

.dialog:focus-visible {
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-pop);
}

.dialog-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.dialog-head h2 {
  font-size: var(--text-xl);
}

.dialog-close {
  width: 36px;
  height: 36px;
  margin-right: -8px;
  border: 0;
  border-radius: var(--radius-sm);
  display: grid;
  place-items: center;
  background: transparent;
  color: var(--ink-3);
}

.dialog-close:hover {
  background: var(--surface-2);
  color: var(--ink);
}

.dialog-desc {
  margin-top: 6px;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

@keyframes dialog-fade {
  from {
    opacity: 0;
  }
}
</style>
