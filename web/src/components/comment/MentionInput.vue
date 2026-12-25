<template>
  <div class="mention">
    <textarea
      :id="id"
      ref="textarea"
      v-model="text"
      class="input"
      :rows="rows"
      maxlength="500"
      :placeholder="placeholder"
      role="combobox"
      aria-autocomplete="list"
      :aria-expanded="open"
      :aria-controls="`${id}-list`"
      :aria-activedescendant="open ? `${id}-option-${active}` : undefined"
      @input="detect"
      @click="detect"
      @blur="close"
      @keydown="onKeydown"
    />
    <ul v-show="open" :id="`${id}-list`" class="mention-list" role="listbox" aria-label="提及的人">
      <li
        v-for="(option, index) in matches"
        :id="`${id}-option-${index}`"
        :key="option.value"
        role="option"
        :aria-selected="index === active"
        @mousedown.prevent="pick(option)"
      >
        <b>{{ option.label }}</b
        ><small>@{{ option.value }}</small>
      </li>
    </ul>
  </div>
</template>

<script setup>
import { computed, nextTick, ref } from 'vue'

const props = defineProps({
  id: { type: String, required: true },
  // [{ value: 用户名, label: 昵称 }]
  options: { type: Array, default: () => [] },
  placeholder: { type: String, default: '' },
  rows: { type: Number, default: 3 },
})
const emit = defineEmits(['submit'])
const text = defineModel({ type: String, default: '' })

const textarea = ref(null)
// 正在输入的 @ 片段；null 表示没有在输入
const keyword = ref(null)
const active = ref(0)

const matches = computed(() => {
  if (keyword.value === null) return []
  const word = keyword.value.toLowerCase()
  return props.options
    .filter((option) => option.value.toLowerCase().startsWith(word) || option.label.toLowerCase().includes(word))
    .slice(0, 6)
})
const open = computed(() => matches.value.length > 0)

const detect = () => {
  const el = textarea.value
  const before = el.value.slice(0, el.selectionStart)
  keyword.value = /(?:^|[^A-Za-z0-9_])@([^\s@]{0,20})$/.exec(before)?.[1] ?? null
  active.value = 0
}
const close = () => (keyword.value = null)

const pick = async (option) => {
  const el = textarea.value
  const caret = el.selectionStart
  const start = caret - keyword.value.length
  text.value = `${text.value.slice(0, start)}${option.value} ${text.value.slice(caret)}`
  close()
  await nextTick()
  const position = start + option.value.length + 1
  el.focus()
  el.setSelectionRange(position, position)
}

const onKeydown = (event) => {
  // 输入法选词时的回车不处理
  if (event.isComposing) return
  if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
    event.preventDefault()
    emit('submit')
    return
  }
  if (!open.value) return
  const count = matches.value.length
  if (event.key === 'ArrowDown') active.value = (active.value + 1) % count
  else if (event.key === 'ArrowUp') active.value = (active.value - 1 + count) % count
  else if (event.key === 'Enter' || event.key === 'Tab') pick(matches.value[active.value])
  else if (event.key === 'Escape') close()
  else return
  event.preventDefault()
}

defineExpose({ focus: () => textarea.value?.focus() })
</script>

<style scoped>
.mention {
  position: relative;
}

.mention-list {
  position: absolute;
  z-index: 10;
  top: calc(100% + 4px);
  left: 0;
  min-width: 220px;
  padding: 6px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
  box-shadow: var(--shadow-pop);
}

.mention-list li {
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  display: flex;
  align-items: baseline;
  gap: 8px;
  cursor: pointer;
}

.mention-list li[aria-selected='true'] {
  background: var(--surface-2);
}

.mention-list b {
  font-weight: 500;
}

.mention-list small {
  color: var(--ink-3);
}
</style>
