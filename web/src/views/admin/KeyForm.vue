<template>
  <form class="admin-form" @submit.prevent="$emit('submit', { name, scopes })">
    <div class="field">
      <label :for="`${uid}-name`">名字</label>
      <input
        :id="`${uid}-name`"
        v-model.trim="name"
        class="input"
        maxlength="40"
        placeholder="例如：家里的 Claude Code"
        required
      />
    </div>
    <fieldset>
      <legend>允许它做什么</legend>
      <label v-for="scope in SCOPES" :key="scope.code" class="scope">
        <input v-model="scopes" type="checkbox" :value="scope.code" />
        <span
          >{{ scope.text }}<small v-if="scope.note">{{ scope.note }}</small></span
        >
      </label>
    </fieldset>
    <UiButton type="submit" variant="primary" :loading="busy" :disabled="!scopes.length">{{ action }}</UiButton>
  </form>
</template>

<script setup>
import { ref, useId } from 'vue'
import UiButton from '../../components/ui/UiButton.vue'
import { DEFAULT_SCOPES, SCOPES } from './labels'

const props = defineProps({
  apiKey: { type: Object, default: null },
  action: { type: String, default: '保存' },
  busy: { type: Boolean, default: false },
})
defineEmits(['submit'])

const uid = useId()
const name = ref(props.apiKey?.name || '')
const scopes = ref([...(props.apiKey?.scopes || DEFAULT_SCOPES)])
</script>

<style scoped>
form {
  margin-top: 18px;
}

fieldset {
  margin: 0;
  padding: 0;
  border: 0;
  display: grid;
  gap: 4px;
}

legend {
  margin-bottom: 6px;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.scope {
  min-height: 34px;
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
}

.scope input {
  width: 17px;
  height: 17px;
  accent-color: var(--accent);
}

small {
  margin-left: 10px;
  color: var(--ink-3);
  font-size: var(--text-xs);
}
</style>
