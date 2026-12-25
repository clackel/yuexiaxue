<template>
  <section aria-label="邀请码">
    <p class="admin-intro">注册需要邀请码，每个只能用一次。</p>
    <form class="invite-form" @submit.prevent="create">
      <div class="field">
        <label for="invite-note">给谁用（选填，只有你能看到）</label>
        <input id="invite-note" v-model.trim="note" class="input" maxlength="60" />
      </div>
      <div class="field days">
        <label for="invite-days">有效期</label>
        <select id="invite-days" v-model.number="days" class="input">
          <option :value="1">1 天</option>
          <option :value="7">7 天</option>
          <option :value="30">30 天</option>
        </select>
      </div>
      <UiButton type="submit" variant="primary" :loading="busy">生成邀请码</UiButton>
    </form>

    <UiSkeleton v-if="loading && !data" :lines="4" />
    <p v-else-if="data && !data.length" class="meta">还没有生成过邀请码。</p>
    <ul v-else-if="data" class="admin-list">
      <li v-for="invite in data" :key="invite.id" class="admin-row">
        <div class="admin-main">
          <p>
            <code>{{ invite.code }}</code> {{ invite.note }}
          </p>
          <p class="meta">{{ stateOf(invite) }}</p>
        </div>
        <template v-if="isUsable(invite)">
          <UiButton size="sm" @click="copy(invite.code)">复制</UiButton>
          <UiButton size="sm" variant="ghost" @click="remove(invite)">作废</UiButton>
        </template>
      </li>
    </ul>
  </section>
</template>

<script setup>
import { ref } from 'vue'
import { adminApi } from '../../api'
import UiButton from '../../components/ui/UiButton.vue'
import UiSkeleton from '../../components/ui/UiSkeleton.vue'
import { toast } from '../../components/ui/toast'
import { formatDate, formatDateTime } from '../../utils/date'
import { useAdminList } from './useAdminList'
import './admin.css'

const { data, loading, busy, act } = useAdminList(adminApi.invites)
const note = ref('')
const days = ref(7)

const isExpired = (invite) => new Date(invite.expiresTime) < new Date()
const isUsable = (invite) => !invite.usedTime && !isExpired(invite)
const stateOf = (invite) => {
  if (invite.usedTime) return `${invite.usedByNickname || '已注销用户'} 在 ${formatDate(invite.usedTime)}用掉了`
  return isExpired(invite) ? '已过期' : `${formatDateTime(invite.expiresTime)} 前有效`
}

const copy = async (code) => {
  try {
    await navigator.clipboard.writeText(code)
    toast.success('邀请码已复制')
  } catch {
    toast.info(`邀请码：${code}`)
  }
}
const create = async () => {
  const result = await act(() => adminApi.createInvite({ note: note.value, days: days.value }))
  if (!result) return
  note.value = ''
  copy(result.code)
}
const remove = (invite) =>
  act(() => adminApi.removeInvite(invite.id), {
    ask: { title: '作废这个邀请码？', text: `${invite.code} 将不能再用来注册。`, action: '作废' },
    done: '已作废',
  })
</script>

<style scoped>
.invite-form {
  margin-bottom: 28px;
  display: flex;
  flex-wrap: wrap;
  align-items: end;
  gap: 12px;
}

.invite-form .field {
  min-width: min(260px, 100%);
}

.invite-form .days {
  min-width: 110px;
}

code {
  margin-right: 8px;
  font-family: var(--font-mono);
  font-weight: 600;
  letter-spacing: 0.04em;
}
</style>
