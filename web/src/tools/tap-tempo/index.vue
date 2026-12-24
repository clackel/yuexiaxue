<template>
  <div class="tool">
    <button
      ref="pad"
      type="button"
      class="pad"
      :class="{ hit }"
      @pointerdown.prevent="tap"
      @keydown.space.prevent="onSpace"
    >
      <span class="bpm" :class="{ empty: !bpm }">{{ bpm ? bpm.toFixed(1) : '0' }}</span>
      <span class="unit">BPM</span>
      <span class="hint">{{ hint }}</span>
    </button>

    <div class="row">
      <div class="field">
        <label for="tt-bpm">节拍器速度</label>
        <input id="tt-bpm" v-model.number="speed" class="input" type="number" inputmode="numeric" min="30" max="300" />
      </div>
      <UiButton :variant="playing ? 'plain' : 'primary'" @click="playing ? stop() : play()">
        <component :is="playing ? Square : Play" :size="18" aria-hidden="true" />{{ playing ? '停止' : '播放节拍' }}
      </UiButton>
      <UiButton :disabled="!taps.length" @click="taps = []">重新测</UiButton>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Play, Square } from '@lucide/vue'
import UiButton from '../../components/ui/UiButton.vue'
import { audioContext, beep } from '../shared/sound'
import { addTap, tempoFrom } from './tempo'

const pad = ref(null)
const taps = ref([])
const hit = ref(false)
const speed = ref(120)
const playing = ref(false)
let hitTimer = 0
let scheduler = 0

const bpm = computed(() => tempoFrom(taps.value))
const hint = computed(() => {
  if (!taps.value.length) return '跟着歌的拍子点这里，或者按空格'
  if (!bpm.value) return '继续点'
  return taps.value.length < 8 ? '再多点几下会更准' : `已经点了 ${taps.value.length} 下，结果很稳了`
})

const tap = () => {
  taps.value = addTap(taps.value, performance.now())
  hit.value = true
  clearTimeout(hitTimer)
  hitTimer = setTimeout(() => (hit.value = false), 90)
}
const onSpace = (event) => !event.repeat && tap()
watch(bpm, (value) => value && (speed.value = Math.min(300, Math.max(30, Math.round(value)))))

const play = () => {
  const audio = audioContext()
  let next = audio.currentTime + 0.05
  let beat = 0
  playing.value = true
  // 提前一小段时间排好声音，节拍不受页面卡顿影响
  scheduler = setInterval(() => {
    const interval = 60 / Math.min(300, Math.max(30, speed.value || 120))
    while (next < audio.currentTime + 0.15) {
      beep({ frequency: beat % 4 ? 880 : 1320, duration: 0.05, at: next })
      next += interval
      beat += 1
    }
  }, 40)
}
const stop = () => {
  clearInterval(scheduler)
  playing.value = false
}

onMounted(() => pad.value?.focus({ preventScroll: true }))
onBeforeUnmount(() => {
  stop()
  clearTimeout(hitTimer)
})
</script>

<style scoped>
.tool {
  display: grid;
  gap: 24px;
}

.pad {
  width: 100%;
  min-height: 300px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-lg);
  display: grid;
  place-content: center;
  justify-items: center;
  background: var(--surface);
  touch-action: manipulation;
  user-select: none;
}

.pad.hit {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.pad:focus-visible {
  border-radius: var(--radius-lg);
}

.bpm {
  font-size: 84px;
  font-weight: 600;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.bpm.empty {
  color: var(--line-strong);
}

.unit {
  color: var(--ink-3);
}

.hint {
  margin-top: 14px;
  color: var(--ink-2);
}

.row {
  display: flex;
  flex-wrap: wrap;
  align-items: end;
  justify-content: center;
  gap: 12px;
}

.row .field {
  width: 130px;
}
</style>
