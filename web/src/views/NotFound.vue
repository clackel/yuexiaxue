<template>
  <div class="page">
    <UiEmpty heading :image="mediaUrl(settings.notFoundImage)" text="这里什么都没有，页面可能已经搬走了">
      <UiButton to="/" variant="primary">回到首页</UiButton>
    </UiEmpty>
  </div>
</template>

<script setup>
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import { usePageTitle } from '../composables/usePageTitle'
import { useSite } from '../composables/useSite'
import { mediaUrl } from '../utils/media'

const { settings } = useSite()
usePageTitle('没有找到')
</script>
