<template>
  <UiDialog
    :open="Boolean(secret)"
    :title="title"
    :description="description"
    width="520px"
    @update:open="$emit('close')"
  >
    <div class="secret">
      <label class="sr-only" for="secret-value">{{ title }}</label>
      <input id="secret-value" ref="input" class="input" :value="secret" readonly @focus="$event.target.select()" />
      <UiButton variant="primary" @click="copy">复制</UiButton>
    </div>
    <slot />
  </UiDialog>
</template>

<script setup>
import { ref } from 'vue'
import UiButton from './UiButton.vue'
import UiDialog from './UiDialog.vue'
import { toast } from './toast'

const props = defineProps({
  secret: { type: String, default: '' },
  title: { type: String, required: true },
  description: { type: String, default: '' },
})
defineEmits(['close'])
const input = ref(null)

const copy = async () => {
  try {
    await navigator.clipboard.writeText(props.secret)
    toast.success('已复制')
  } catch {
    input.value.select()
    toast.info('浏览器不允许自动复制，请手动复制选中的内容')
  }
}
</script>

<style scoped>
.secret {
  margin-top: 18px;
  display: flex;
  gap: 10px;
}

.secret .input {
  font-family: var(--font-mono);
  font-size: var(--text-sm);
}
</style>
