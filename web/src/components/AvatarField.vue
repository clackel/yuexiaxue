<template>
  <div class="avatar-field">
    <UiAvatar :src="userInfo?.avatar || ''" :name="userInfo?.nickname || ''" :size="72" />
    <UiButton :loading="uploading" @click="input.click()">换头像</UiButton>
    <input ref="input" type="file" hidden :accept="IMAGE_ACCEPT" @change="change" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { userApi } from '../api'
import { useUser } from '../composables/useUser'
import { IMAGE_ACCEPT, uploadImage } from '../utils/upload'
import UiAvatar from './ui/UiAvatar.vue'
import UiButton from './ui/UiButton.vue'
import { toast } from './ui/toast'

const { userInfo, saveUser } = useUser()
const input = ref(null)
const uploading = ref(false)

const change = async () => {
  const [file] = input.value.files
  if (!file) return
  uploading.value = true
  try {
    saveUser(await userApi.updateAvatar(await uploadImage(file)))
    toast.success('头像换好了')
  } catch (error) {
    if (!error.response) toast.error(error.message)
  } finally {
    uploading.value = false
    if (input.value) input.value.value = ''
  }
}
</script>

<style scoped>
.avatar-field {
  display: flex;
  align-items: center;
  gap: 18px;
}
</style>
