<template>
  <section aria-label="外观">
    <p class="admin-intro">图片会公开显示，请用自己的或有授权的图。没有上传的位置会用默认图。</p>
    <form v-if="form" @submit.prevent="save">
      <div class="admin-form">
        <div class="field">
          <label for="look-tagline">首页一句话介绍</label>
          <input
            id="look-tagline"
            v-model.trim="form.tagline"
            class="input"
            maxlength="60"
            placeholder="写点日常，画点画。"
          />
        </div>
        <label class="snow"><input v-model="form.snow" type="checkbox" />首页封面飘雪（访客自己也能关）</label>
      </div>
      <div class="slots">
        <ImageSlot
          v-for="slot in slots"
          :key="slot.name"
          v-model="form[slot.name]"
          v-bind="slot"
          @uploading="uploading += $event ? 1 : -1"
        />
      </div>
      <div class="actions">
        <UiButton type="submit" variant="primary" :loading="saving" :disabled="!changed || uploading > 0"
          >保存外观</UiButton
        >
        <span v-if="uploading" class="meta">图片传完就可以保存</span>
        <span v-else-if="changed" class="meta">有修改还没保存</span>
      </div>
    </form>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { adminApi } from '../../api'
import cover from '../../assets/cover-sm.webp'
import UiButton from '../../components/ui/UiButton.vue'
import { toast } from '../../components/ui/toast'
import { useSite } from '../../composables/useSite'
import ImageSlot from './ImageSlot.vue'
import './admin.css'

const slots = [
  { name: 'coverLight', title: '首页封面（白天）', note: '横图，建议宽 2400 以上，重点放在中间偏上', fallback: cover },
  { name: 'coverDark', title: '首页封面（夜里）', note: '不传时用白天那张，并加一层夜色', fallback: cover },
  { name: 'loginImage', title: '登录框插图', note: '横图，不传时不显示' },
  { name: 'emptyImage', title: '空页面插图', note: '收藏、通知等还没有内容时显示' },
  { name: 'notFoundImage', title: '找不到页面插图', note: '打开不存在的地址时显示' },
]

const { settings, loadSite, applySite } = useSite()
const form = ref(null)
const saved = ref('')
const saving = ref(false)
const uploading = ref(0)
const changed = computed(() => JSON.stringify(form.value) !== saved.value)

const reset = () => {
  form.value = { ...settings.value }
  saved.value = JSON.stringify(form.value)
}
const save = async () => {
  saving.value = true
  try {
    applySite(await adminApi.saveSite(form.value))
    reset()
    toast.success('外观已更新')
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadSite()
  reset()
})
</script>

<style scoped>
.snow {
  display: flex;
  align-items: center;
  gap: 10px;
}

.snow input {
  width: 17px;
  height: 17px;
  accent-color: var(--accent);
}

.slots {
  margin: 28px 0;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(300px, 100%), 1fr));
  gap: 24px 20px;
}

.actions {
  display: flex;
  align-items: center;
  gap: 14px;
}
</style>
