<template>
  <div class="tags" @click="input?.focus()">
    <span v-for="tag in tags" :key="tag" class="tag">
      {{ tag }}
      <button type="button" :aria-label="`去掉标签 ${tag}`" @click.stop="remove(tag)">
        <X :size="14" aria-hidden="true" />
      </button>
    </span>
    <input
      v-if="tags.length < ARTICLE_TAG_LIMIT"
      id="tag-input"
      ref="input"
      v-model="text"
      list="tag-options"
      :maxlength="ARTICLE_TAG_LENGTH + 1"
      :placeholder="tags.length ? '再加一个' : '标签，按回车添加'"
      aria-label="添加标签"
      autocomplete="off"
      enterkeyhint="done"
      @keydown.enter.prevent="onEnter"
      @keydown.backspace="!text && tags.length && remove(tags[tags.length - 1])"
      @input="onInput"
      @blur="add"
    />
    <datalist id="tag-options">
      <option v-for="option in options" :key="option.name" :value="option.name" />
    </datalist>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { X } from '@lucide/vue'
import { articleApi } from '../../api'
import { ARTICLE_TAG_LENGTH, ARTICLE_TAG_LIMIT } from '../../utils/articleValidation'

const tags = defineModel({ type: Array, required: true })
const input = ref(null)
const text = ref('')
const known = ref([])
const options = computed(() => known.value.filter((tag) => !tags.value.includes(tag.name)))

const remove = (tag) => {
  tags.value = tags.value.filter((item) => item !== tag)
  input.value?.focus()
}

const add = () => {
  const tag = text.value.replace(/^#+/, '').replace(/[,，]/g, '').trim()
  text.value = ''
  if (!tag || tags.value.length >= ARTICLE_TAG_LIMIT) return
  if (tags.value.some((item) => item.toLowerCase() === tag.toLowerCase())) return
  tags.value = [...tags.value, tag]
}

// 输入法选字时按的回车不算
const onEnter = (event) => !event.isComposing && add()
// 逗号直接分隔；从候选列表里点选时 inputType 不是普通输入
const onInput = (event) => {
  if (event.isComposing) return
  const picked = !event.inputType || event.inputType === 'insertReplacementText'
  if (/[,，]/.test(text.value) || (picked && known.value.some((tag) => tag.name === text.value))) add()
}

onMounted(async () => {
  known.value = (await articleApi.tags().catch(() => [])) || []
})
</script>

<style scoped>
.tags {
  min-height: 42px;
  padding: 5px 8px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  background: var(--surface);
  cursor: text;
}

.tags:focus-within {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-soft);
}

.tag {
  height: 30px;
  padding-left: 10px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: var(--text-sm);
}

.tag button {
  width: 28px;
  height: 30px;
  padding: 0;
  border: 0;
  display: grid;
  place-items: center;
  background: none;
  color: inherit;
}

input {
  min-width: 130px;
  height: 30px;
  padding: 0 4px;
  border: 0;
  flex: 1;
  background: none;
  font-size: 15px;
}

input:focus-visible {
  box-shadow: none;
}
</style>
