<template>
  <div class="toasts" aria-live="polite" aria-atomic="false">
    <TransitionGroup name="toast">
      <div v-for="item in toasts" :key="item.id" class="toast" :class="`toast--${item.type}`">
        <component :is="icons[item.type]" :size="18" aria-hidden="true" />
        <span>{{ item.text }}</span>
        <button type="button" aria-label="关闭提示" @click="dismiss(item.id)">
          <X :size="16" aria-hidden="true" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<script setup>
import { CircleAlert, CircleCheck, Info, X } from '@lucide/vue'
import { dismiss, toasts } from './toast'

const icons = { success: CircleCheck, error: CircleAlert, info: Info }
</script>

<style scoped>
.toasts {
  position: fixed;
  z-index: 80;
  top: calc(var(--nav-height) + 12px);
  left: 50%;
  width: max-content;
  max-width: calc(100vw - 32px);
  display: grid;
  justify-items: center;
  gap: 8px;
  transform: translateX(-50%);
}

.toast {
  padding: 10px 10px 10px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: flex;
  align-items: center;
  gap: 10px;
  background: var(--surface);
  box-shadow: var(--shadow-pop);
  font-size: 15px;
}

.toast svg {
  flex: none;
  color: var(--accent);
}

.toast--error svg {
  color: var(--danger);
}

.toast button {
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 6px;
  display: grid;
  place-items: center;
  background: none;
}

.toast button svg {
  color: var(--ink-3);
}

.toast-enter-active,
.toast-leave-active {
  transition:
    opacity 0.18s,
    transform 0.18s;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}
</style>
