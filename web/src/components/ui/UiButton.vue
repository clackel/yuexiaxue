<template>
  <component
    :is="tag"
    class="btn"
    :class="[`btn--${variant}`, `btn--${size}`]"
    :to="to || undefined"
    :type="tag === 'button' ? type : undefined"
    :disabled="tag === 'button' ? disabled || loading : undefined"
    :aria-busy="loading || undefined"
  >
    <LoaderCircle v-if="loading" class="btn-spinner" :size="16" aria-hidden="true" />
    <slot />
  </component>
</template>

<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { LoaderCircle } from '@lucide/vue'

const props = defineProps({
  // primary 主要操作，plain 次要操作，ghost 无边框，danger 不可恢复的操作
  variant: { type: String, default: 'plain' },
  size: { type: String, default: 'md' },
  type: { type: String, default: 'button' },
  to: { type: [String, Object], default: null },
  disabled: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
})

const tag = computed(() => (props.to ? RouterLink : 'button'))
</script>

<style scoped>
.btn {
  min-height: 42px;
  padding: 0 18px;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: transparent;
  font-size: 15px;
  font-weight: 500;
  white-space: nowrap;
  transition:
    background-color 0.15s,
    border-color 0.15s,
    color 0.15s;
}

.btn--sm {
  min-height: 34px;
  padding: 0 12px;
  gap: 6px;
  font-size: var(--text-sm);
}

.btn--icon {
  width: 42px;
  padding: 0;
}

.btn--primary {
  background: var(--accent);
  color: var(--accent-ink);
}

.btn--primary:hover:not(:disabled) {
  background: var(--accent-hover);
}

.btn--plain {
  border-color: var(--line-strong);
  background: var(--surface);
  color: var(--ink);
}

.btn--plain:hover:not(:disabled) {
  border-color: var(--accent);
  color: var(--accent);
}

.btn--ghost {
  color: var(--ink-2);
}

.btn--ghost:hover:not(:disabled) {
  background: var(--surface-2);
  color: var(--ink);
}

.btn--danger {
  border-color: var(--danger);
  color: var(--danger);
}

.btn--danger:hover:not(:disabled) {
  background: var(--danger-soft);
}

.btn[aria-pressed='true'] {
  border-color: var(--accent);
  background: var(--accent-soft);
  color: var(--accent);
}

.btn:disabled {
  opacity: 0.55;
}

.btn-spinner {
  animation: btn-spin 0.9s linear infinite;
}

@keyframes btn-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
