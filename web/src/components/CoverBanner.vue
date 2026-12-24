<template>
  <section class="cover" aria-label="封面">
    <img
      :src="cover.src"
      :srcset="cover.srcset"
      sizes="(max-width: 1184px) 100vw, 1120px"
      width="2400"
      height="1200"
      fetchpriority="high"
      alt=""
    />
    <div v-if="cover.tinted" class="cover-night" />
    <SnowLayer v-if="snowOn && settings.snow" />
  </section>
</template>

<script setup>
import SnowLayer from './layout/SnowLayer.vue'
import { useSite } from '../composables/useSite'
import { useSnow } from '../composables/useSnow'

const { settings, cover } = useSite()
const { snowOn } = useSnow()
</script>

<style scoped>
.cover {
  position: relative;
  aspect-ratio: 14 / 5;
  overflow: hidden;
  border-radius: var(--radius-lg);
  background: var(--surface-2);
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 50% 16%;
}

/* 只有一张白天的封面时，夜里叠一层夜色，中间留一点月光 */
.cover-night {
  position: absolute;
  inset: 0;
  background: radial-gradient(48% 95% at 72% 32%, rgb(104 122 214 / 0.42), rgb(26 38 104 / 0.82));
  mix-blend-mode: multiply;
}

@media (max-width: 620px) {
  .cover {
    aspect-ratio: 2 / 1;
    border-radius: var(--radius);
  }

  .cover img {
    object-position: 70% 0;
  }
}
</style>
