<template>
  <div>
    <h2>{{ title }}</h2>
    <p class="meta">{{ note }}</p>
    <div class="frame">
      <img v-if="model" :src="thumbUrl(model, 1200)" :alt="title" />
      <span v-else class="meta">默认</span>
    </div>
    <div class="buttons">
      <UiButton size="sm" :loading="progress >= 0" @click="input.click()">{{
        progress >= 0 ? `${Math.round(progress * 100)}%` : model ? '换一张' : '上传'
      }}</UiButton>
      <UiButton v-if="model" size="sm" variant="ghost" @click="model = ''">用默认</UiButton>
      <input ref="input" type="file" hidden :accept="IMAGE_ACCEPT" @change="upload" />
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import UiButton from '../../components/ui/UiButton.vue'
import { toast } from '../../components/ui/toast'
import { thumbUrl } from '../../utils/media'
import { IMAGE_ACCEPT, uploadImage } from '../../utils/upload'

defineProps({
  title: { type: String, required: true },
  note: { type: String, default: '' },
})
const model = defineModel({ type: String, default: '' })
const input = ref(null)
const progress = ref(-1)

const upload = async () => {
  const [file] = input.value.files
  if (!file) return
  progress.value = 0
  try {
    model.value = await uploadImage(file, (value) => (progress.value = value))
  } catch (error) {
    toast.error(error.message)
  } finally {
    progress.value = -1
    if (input.value) input.value.value = ''
  }
}
</script>

<style scoped>
h2 {
  font-size: var(--text-md);
}

.frame {
  height: 150px;
  margin: 10px 0;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: grid;
  place-items: center;
  background: var(--surface-2);
}

.frame img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.buttons {
  display: flex;
  gap: 8px;
}
</style>
