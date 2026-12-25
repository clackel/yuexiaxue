<template>
  <div class="tool">
    <div class="modes" role="group" aria-label="模式">
      <UiButton
        v-for="item in MODES"
        :key="item.key"
        size="sm"
        :aria-pressed="mode === item.key"
        @click="switchMode(item.key)"
      >
        {{ item.name }}
      </UiButton>
    </div>

    <div class="face">
      <MoonMark :size="260" :phase="progress * 0.5" />
      <p class="clock" role="timer" :aria-label="`剩余 ${formatClock(remaining)}`">{{ formatClock(remaining) }}</p>
    </div>

    <div class="buttons">
      <UiButton variant="primary" @click="running ? pause() : start()">
        <component :is="running ? Pause : Play" :size="18" aria-hidden="true" />{{ running ? '暂停' : '开始' }}
      </UiButton>
      <UiButton @click="reset"><RotateCcw :size="18" aria-hidden="true" />重来</UiButton>
    </div>
    <p class="rounds" aria-live="polite">
      {{ rounds ? `这次已经专注了 ${rounds} 轮` : '开始后可以切到别的标签页，时间会显示在标签标题上' }}
    </p>

    <fieldset class="settings">
      <legend>每段多久（分钟）</legend>
      <div v-for="item in MODES" :key="item.key" class="field">
        <label :for="`ft-${item.key}`">{{ item.name }}</label>
        <input
          :id="`ft-${item.key}`"
          class="input"
          type="number"
          inputmode="numeric"
          min="1"
          max="180"
          :value="minutes[item.key]"
          @change="setMinutes(item.key, $event)"
        />
      </div>
    </fieldset>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Pause, Play, RotateCcw } from '@lucide/vue'
import MoonMark from '../../components/MoonMark.vue'
import UiButton from '../../components/ui/UiButton.vue'
import { toast } from '../../components/ui/toast'
import { audioContext, beep } from '../shared/sound'
import { useStored } from '../shared/useStored'
import { formatClock, nextMode } from './timer'

const MODES = [
  { key: 'focus', name: '专注' },
  { key: 'short', name: '短休息' },
  { key: 'long', name: '长休息' },
]

const valid = (value) => MODES.every(({ key }) => value[key] >= 1 && value[key] <= 180)
const minutes = useStored('focus-timer', { focus: 25, short: 5, long: 15 }, valid)
const mode = ref('focus')
const running = ref(false)
const rounds = ref(0)
const total = computed(() => minutes.value[mode.value] * 60000)
const remaining = ref(total.value)
const progress = computed(() => 1 - remaining.value / total.value)
const originalTitle = document.title
let endAt = 0
let timer = 0

// 用结束时刻推算，标签页在后台被浏览器降速时也不会走慢
const tick = () => {
  remaining.value = Math.max(0, endAt - Date.now())
  if (remaining.value === 0) finish()
}
const start = () => {
  // 借这次点击取得播放声音的许可
  audioContext()
  endAt = Date.now() + remaining.value
  running.value = true
  timer = setInterval(tick, 250)
}
const pause = () => {
  running.value = false
  clearInterval(timer)
}
const reset = () => {
  pause()
  remaining.value = total.value
}
const switchMode = (key) => {
  mode.value = key
  reset()
}
const finish = () => {
  const now = audioContext().currentTime
  ;[0, 0.28, 0.56].forEach((offset, index) => beep({ frequency: 660 + index * 110, duration: 0.5, at: now + offset }))
  const wasFocus = mode.value === 'focus'
  if (wasFocus) rounds.value += 1
  toast.success(wasFocus ? '这一轮专注完成了，休息一下' : '休息结束，可以开始下一轮了')
  switchMode(nextMode(mode.value, rounds.value))
}
const setMinutes = (key, event) => {
  const value = Math.min(180, Math.max(1, Math.round(Number(event.target.value)) || 1))
  event.target.value = value
  minutes.value[key] = value
  if (key === mode.value) reset()
}

watch([remaining, running], () => {
  document.title = running.value
    ? `${formatClock(remaining.value)} ${MODES.find(({ key }) => key === mode.value).name}`
    : originalTitle
})
onBeforeUnmount(pause)
</script>

<style scoped>
.tool {
  display: grid;
  justify-items: center;
  gap: 24px;
}

.modes,
.buttons {
  display: flex;
  gap: 8px;
}

.face {
  display: grid;
  justify-items: center;
  gap: 12px;
}

.face svg {
  max-width: 56vw;
  height: auto;
}

.clock {
  font-size: 60px;
  font-weight: 600;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}

.rounds {
  color: var(--ink-2);
  font-size: var(--text-sm);
  text-align: center;
}

.settings {
  width: 100%;
  max-width: 420px;
  margin: 8px 0 0;
  padding: 0;
  border: 0;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.settings legend {
  margin-bottom: 10px;
  padding: 0;
  color: var(--ink-2);
  font-size: var(--text-sm);
}
</style>
