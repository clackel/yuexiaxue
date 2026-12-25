<template>
  <div class="grid">
    <ArticleCard
      v-for="(article, index) in articles"
      :key="article.id"
      :article="article"
      :feature="feature && index === 0"
      :class="{ wide: feature && index === 0 }"
    />
  </div>
</template>

<script setup>
import ArticleCard from './ArticleCard.vue'

defineProps({
  articles: { type: Array, required: true },
  feature: { type: Boolean, default: false },
})
</script>

<style scoped>
.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(300px, 100%), 1fr));
  gap: 20px;
}

.wide {
  grid-column: 1 / -1;
}

@media (max-width: 620px) {
  .grid {
    gap: 12px;
  }
}
</style>
