<template>
  <UiDialog
    :open="Boolean(pendingConfirm)"
    :title="shown.title"
    :description="shown.text"
    @update:open="!$event && pendingConfirm?.resolve(false)"
  >
    <div class="confirm-actions">
      <UiButton @click="pendingConfirm?.resolve(false)">取消</UiButton>
      <UiButton :variant="shown.danger ? 'danger' : 'primary'" @click="pendingConfirm?.resolve(true)">
        {{ shown.action }}
      </UiButton>
    </div>
  </UiDialog>
</template>

<script setup>
import { shallowRef, watch } from 'vue'
import UiButton from './UiButton.vue'
import UiDialog from './UiDialog.vue'
import { pendingConfirm } from './confirm'

// 关闭动画期间保留文字，避免对话框突然变空
const shown = shallowRef({ title: '请确认' })
watch(pendingConfirm, (value) => value && (shown.value = value), { immediate: true })
</script>

<style scoped>
.confirm-actions {
  margin-top: 24px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
