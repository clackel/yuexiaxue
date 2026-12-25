<template>
  <div class="tool">
    <ul v-if="list.length" class="days">
      <li v-for="item in list" :key="item.id">
        <div class="day-text">
          <b>{{ item.name }}</b>
          <span class="meta">
            {{
              item.target.toLocaleDateString('zh-CN', {
                year: 'numeric',
                month: 'long',
                day: 'numeric',
                weekday: 'short',
              })
            }}
            <template v-if="item.repeat === 'lunar'">，每年农历{{ lunarText(item.target) }}</template>
            <template v-else-if="item.repeat === 'solar'">，每年</template>
          </span>
        </div>
        <p class="day-count">
          <template v-if="item.days === 0"><strong>今天</strong></template>
          <template v-else>
            {{ item.days > 0 ? '还有' : '已经' }}<strong>{{ Math.abs(item.days) }}</strong
            >天
          </template>
        </p>
        <UiButton size="sm" variant="ghost" :aria-label="`删除 ${item.name}`" @click="removeItem(item)">
          <X :size="18" aria-hidden="true" />
        </UiButton>
      </li>
    </ul>
    <p v-else class="none">还没有日子，在下面加一个。</p>

    <form class="add" @submit.prevent="add">
      <div class="field grow">
        <label for="cd-name">名字</label>
        <input
          id="cd-name"
          v-model.trim="form.name"
          class="input"
          maxlength="30"
          placeholder="比如：外婆生日"
          required
        />
      </div>
      <div class="field">
        <label for="cd-date">日期</label>
        <input id="cd-date" v-model="form.date" class="input" type="date" min="1901-01-01" max="2049-12-31" required />
      </div>
      <div class="field">
        <label for="cd-repeat">重复</label>
        <select id="cd-repeat" v-model="form.repeat" class="input">
          <option value="none">只有这一次</option>
          <option value="solar">每年（公历）</option>
          <option value="lunar">每年（农历）</option>
        </select>
      </div>
      <UiButton type="submit" variant="primary">添加</UiButton>
    </form>
    <p v-if="form.repeat === 'lunar' && form.date" class="meta">
      这天是农历{{ lunarText(new Date(`${form.date}T12:00`)) }}，以后每年按这个农历日期算。
    </p>
    <p class="meta">只保存在这台设备的浏览器里，清除浏览器数据会一起清掉。</p>
  </div>
</template>

<script setup>
import { computed, reactive } from 'vue'
import { X } from '@lucide/vue'
import UiButton from '../../components/ui/UiButton.vue'
import { confirm } from '../../components/ui/confirm'
import { lunarText } from '../../utils/lunar'
import { useStored } from '../shared/useStored'
import { resolveCountdown } from './dates'

const now = new Date()
// 第一次打开时放两个例子，可以直接删掉
const examples = [
  { id: 1, name: '春节', date: '2026-02-17', repeat: 'lunar' },
  { id: 2, name: '元旦', date: '2026-01-01', repeat: 'solar' },
]
const items = useStored(
  'countdown',
  examples,
  (value) => Array.isArray(value) && value.every((item) => item.id && item.date)
)
const form = reactive({ name: '', date: '', repeat: 'none' })

// 快到的排前面，已经过去的排最后
const list = computed(() =>
  items.value
    .map((item) => {
      const { date, days } = resolveCountdown(item, now)
      return { ...item, target: date, days }
    })
    .sort((a, b) => (a.days < 0) - (b.days < 0) || Math.abs(a.days) - Math.abs(b.days))
)

const add = () => {
  items.value.push({ id: Date.now(), ...form })
  Object.assign(form, { name: '', date: '', repeat: 'none' })
}
const removeItem = async (item) => {
  if (await confirm({ title: `删除“${item.name}”？`, action: '删除', danger: true })) {
    items.value = items.value.filter(({ id }) => id !== item.id)
  }
}
</script>

<style scoped>
.tool {
  max-width: 760px;
  display: grid;
  gap: 16px;
}

.days li {
  padding: 18px 0;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  gap: 16px;
}

.day-text {
  min-width: 0;
  flex: 1;
  display: grid;
}

.day-text b {
  font-size: var(--text-lg);
  font-weight: 600;
}

.day-count {
  color: var(--ink-2);
  white-space: nowrap;
}

.day-count strong {
  margin: 0 6px;
  color: var(--accent);
  font-size: 34px;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}

.none {
  color: var(--ink-2);
}

.add {
  margin-top: 16px;
  display: flex;
  flex-wrap: wrap;
  align-items: end;
  gap: 12px;
}

.grow {
  flex: 1 1 200px;
}

@media (max-width: 620px) {
  .add .field {
    flex: 1 1 45%;
  }

  .add .grow,
  .add .btn {
    flex-basis: 100%;
  }

  .days li {
    gap: 6px;
  }
}
</style>
