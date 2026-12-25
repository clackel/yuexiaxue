<template>
  <div class="tool">
    <section class="detail" aria-live="polite">
      <MoonMark :size="148" :phase="selected.phase" />
      <div>
        <p class="detail-date">
          {{
            selected.date.toLocaleDateString('zh-CN', {
              year: 'numeric',
              month: 'long',
              day: 'numeric',
              weekday: 'long',
            })
          }}
        </p>
        <p class="detail-name">{{ selected.name }}</p>
        <dl>
          <div>
            <dt>农历</dt>
            <dd>{{ selected.lunarText || '—' }}</dd>
          </div>
          <div>
            <dt>亮面</dt>
            <dd>{{ selected.lit }}%</dd>
          </div>
          <div>
            <dt>下次满月</dt>
            <dd>{{ nextFull }}</dd>
          </div>
        </dl>
      </div>
    </section>

    <section class="calendar">
      <header>
        <h2>{{ view.year }} 年 {{ view.month + 1 }} 月</h2>
        <div>
          <UiButton size="sm" variant="ghost" @click="goToday">今天</UiButton>
          <UiButton size="sm" variant="ghost" aria-label="上个月" @click="move(-1)"
            ><ChevronLeft :size="20"
          /></UiButton>
          <UiButton size="sm" variant="ghost" aria-label="下个月" @click="move(1)"
            ><ChevronRight :size="20"
          /></UiButton>
        </div>
      </header>
      <div class="week" aria-hidden="true">
        <span v-for="name in '一二三四五六日'" :key="name">{{ name }}</span>
      </div>
      <ol class="days">
        <li v-for="blank in month.blanks" :key="`blank-${blank}`" aria-hidden="true" />
        <li v-for="day in month.days" :key="day.key">
          <button
            type="button"
            :class="{ today: day.isToday }"
            :aria-pressed="day.key === selected.key"
            :aria-current="day.isToday ? 'date' : undefined"
            :aria-label="`${day.day} ${day.principal || day.lunarLabel}，农历${day.lunarText}，${day.name}`"
            @click="selected = day"
          >
            <span class="day-number">{{ day.day }}</span>
            <MoonMark :size="26" :phase="day.phase" />
            <small :class="{ principal: day.principal }">{{ day.principal || day.lunarLabel }}</small>
          </button>
        </li>
      </ol>
    </section>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
import MoonMark from '../../components/MoonMark.vue'
import UiButton from '../../components/ui/UiButton.vue'
import { principalPhaseOn } from '../../utils/moonPhase'
import { buildMonth, describeDay } from './month'

const now = new Date()
const view = reactive({ year: now.getFullYear(), month: now.getMonth() })
const selected = ref(describeDay(now))
const month = computed(() => buildMonth(view.year, view.month))

const nextFull = computed(() => {
  const start = selected.value.date
  for (let offset = 0; offset < 31; offset += 1) {
    const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + offset, 12)
    if (principalPhaseOn(date) === '满月') {
      return offset === 0 ? '就在这天' : `${date.getMonth() + 1} 月 ${date.getDate()} 日`
    }
  }
  return ''
})

const move = (delta) => {
  const target = new Date(view.year, view.month + delta, 1)
  view.year = target.getFullYear()
  view.month = target.getMonth()
}
const goToday = () => {
  const today = new Date()
  view.year = today.getFullYear()
  view.month = today.getMonth()
  selected.value = describeDay(today)
}
</script>

<style scoped>
.tool {
  display: grid;
  grid-template-columns: minmax(230px, 300px) minmax(0, 1fr);
  align-items: start;
  gap: 48px;
}

.detail {
  display: grid;
  justify-items: center;
  gap: 24px;
  text-align: center;
}

.detail-date {
  color: var(--ink-2);
  font-size: 15px;
}

.detail-name {
  font-size: var(--text-2xl);
  font-weight: 600;
}

.detail dl {
  margin: 16px 0 0;
  display: grid;
  gap: 4px;
}

.detail dl div {
  display: flex;
  justify-content: space-between;
  gap: 28px;
}

.detail dt {
  color: var(--ink-3);
}

.detail dd {
  margin: 0;
}

.calendar header {
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.calendar h2 {
  font-size: var(--text-xl);
}

.calendar header div {
  display: flex;
}

.week,
.days {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 4px;
}

.week {
  padding: 6px 0;
  color: var(--ink-3);
  font-size: var(--text-xs);
  text-align: center;
}

.days button {
  width: 100%;
  padding: 8px 2px;
  border: 1px solid transparent;
  border-radius: 10px;
  display: grid;
  justify-items: center;
  gap: 5px;
  background: none;
}

.days button:hover {
  background: var(--surface-2);
}

.days button[aria-pressed='true'] {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.day-number {
  font-size: 15px;
  line-height: 1.3;
  font-variant-numeric: tabular-nums;
}

.today .day-number {
  color: var(--accent);
  font-weight: 700;
}

.days small {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.3;
  white-space: nowrap;
}

.days small.principal {
  color: var(--accent);
  font-weight: 600;
}

@media (max-width: 860px) {
  .tool {
    grid-template-columns: minmax(0, 1fr);
    gap: 28px;
  }

  .detail {
    grid-template-columns: auto minmax(0, 1fr);
    justify-items: start;
    align-items: center;
    text-align: left;
  }

  .detail svg {
    width: 104px;
    height: 104px;
  }

  .detail dl {
    margin-top: 8px;
    font-size: var(--text-sm);
  }

  .days small {
    font-size: 11px;
  }
}
</style>
