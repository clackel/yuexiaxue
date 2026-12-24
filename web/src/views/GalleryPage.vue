<template>
  <div class="page">
    <header class="page-head">
      <h1>画廊</h1>
      <p v-if="total">文章里的 {{ total }} 张图</p>
    </header>

    <ul v-if="images.length" class="wall">
      <li v-for="(image, index) in images" :key="`${image.articleId}-${image.url}`">
        <button type="button" :aria-label="`查看大图：${image.alt || image.articleTitle}`" @click="viewing = index">
          <img
            :src="thumbUrl(image.url, 480)"
            :srcset="`${thumbUrl(image.url, 480)} 480w, ${thumbUrl(image.url, 1200)} 1200w`"
            sizes="(max-width: 620px) 48vw, 270px"
            :style="{ aspectRatio: ratio(image) }"
            loading="lazy"
            alt=""
          />
        </button>
      </li>
    </ul>
    <UiSkeleton v-else-if="loading" :lines="8" />
    <UiEmpty v-else-if="error" text="图片没有加载出来"><UiButton @click="loadNext">再试一次</UiButton></UiEmpty>
    <UiEmpty v-else :image="mediaUrl(settings.emptyImage)" text="这里还没有图" />

    <div v-if="images.length && images.length < total" class="more">
      <UiButton :loading="loading" @click="loadNext">加载更多</UiButton>
    </div>

    <ImageViewer v-model="viewing" :images="images">
      <template #extra="{ image }">
        <RouterLink class="source" :to="`/articles/${image.articleId}`">出自《{{ image.articleTitle }}》</RouterLink>
      </template>
    </ImageViewer>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { galleryApi } from '../api'
import ImageViewer from '../components/ImageViewer.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'
import { useSite } from '../composables/useSite'
import { mediaUrl, thumbUrl } from '../utils/media'

const { settings } = useSite()
const { data, loading, error, reload } = useAsync(galleryApi.page)
const images = ref([])
const total = ref(0)
const viewing = ref(-1)
let page = 0

// 特别长的图只露出上半部分，点开看完整的
const ratio = (image) => (image.width && image.height ? Math.max(image.width / image.height, 0.62) : 1)

const loadNext = async () => {
  if (await reload({ page: page + 1 })) page += 1
}

watch(data, (value) => {
  if (!value) return
  images.value.push(...value.items)
  total.value = value.total
})

usePageTitle('画廊')
loadNext()
</script>

<style scoped>
.wall {
  columns: 4 240px;
  column-gap: 16px;
}

.wall li {
  margin-bottom: 16px;
  break-inside: avoid;
}

.wall button {
  width: 100%;
  padding: 0;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: block;
  background: var(--surface-2);
  cursor: zoom-in;
}

.wall button:hover {
  border-color: var(--line-strong);
}

.wall img {
  width: 100%;
  object-fit: cover;
  object-position: top;
}

.more {
  margin-top: 24px;
  text-align: center;
}

.source {
  grid-row: 3;
  color: #a9c6ff;
  font-size: 15px;
  text-align: center;
}

.source:hover {
  text-decoration: underline;
}

@media (max-width: 620px) {
  .wall {
    columns: 2;
    column-gap: 10px;
  }

  .wall li {
    margin-bottom: 10px;
  }
}
</style>
