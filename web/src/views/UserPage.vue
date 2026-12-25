<template>
  <div class="page">
    <UiSkeleton v-if="loading && !data" class="user-loading" :lines="6" />
    <UiEmpty v-else-if="error" heading :image="mediaUrl(settings.notFoundImage)" text="没有找到这个人">
      <UiButton to="/">回到首页</UiButton>
    </UiEmpty>
    <template v-else-if="data">
      <header class="user">
        <UiAvatar :src="mediaUrl(profile.avatar)" :name="profile.nickname || ''" :size="88" />
        <div class="user-main">
          <h1>{{ profile.nickname || profile.username }}</h1>
          <p v-if="profile.bio" class="bio">{{ profile.bio }}</p>
          <p class="meta facts">
            <span>{{ formatDate(profile.createTime) }}加入</span>
            <span v-if="profile.location">{{ profile.location }}</span>
            <a v-if="website" :href="website" target="_blank" rel="noopener noreferrer nofollow">{{ websiteText }}</a>
            <span v-if="profile.followerCount">{{ profile.followerCount }} 人关注</span>
          </p>
        </div>
        <UiButton v-if="profile.ownProfile" to="/settings">编辑资料</UiButton>
        <UiButton v-else :aria-pressed="profile.followedByMe" :disabled="busy" @click="toggleFollow">
          {{ profile.followedByMe ? '已关注' : '关注' }}
        </UiButton>
      </header>

      <h2 class="sr-only">文章</h2>
      <ArticleGrid v-if="data.articles.length" :articles="data.articles" />
      <UiEmpty v-else :image="mediaUrl(settings.emptyImage)" text="还没有发布文章" />
    </template>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { articleApi, userApi } from '../api'
import ArticleGrid from '../components/article/ArticleGrid.vue'
import UiAvatar from '../components/ui/UiAvatar.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'
import { useSite } from '../composables/useSite'
import { useUser } from '../composables/useUser'
import { formatDate } from '../utils/date'
import { mediaUrl } from '../utils/media'

const route = useRoute()
const { token, openAuth } = useUser()
const { settings } = useSite()
const busy = ref(false)
const { data, loading, error, reload } = useAsync(async (id) => {
  const [profile, articles] = await Promise.all([userApi.profile(id), articleApi.byAuthor(id)])
  return { profile, articles: articles || [] }
})

const profile = computed(() => data.value.profile)
const website = computed(() => (/^https?:\/\//i.test(profile.value.website || '') ? profile.value.website : ''))
const websiteText = computed(() => website.value.replace(/^https?:\/\//i, '').replace(/\/$/, ''))

const toggleFollow = async () => {
  if (!token.value) return openAuth('login', route.fullPath)
  busy.value = true
  try {
    const { id, followedByMe } = profile.value
    const updated = await (followedByMe ? userApi.unfollow(id) : userApi.follow(id))
    data.value = { ...data.value, profile: updated }
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    busy.value = false
  }
}

usePageTitle(() => data.value?.profile.nickname)
watch(
  () => [route.params.id, token.value],
  ([id], [oldId] = []) => {
    if (id !== oldId) data.value = null
    if (id) reload(id)
  },
  { immediate: true }
)
</script>

<style scoped>
.user-loading {
  padding-top: 48px;
}

.user {
  padding: 40px 0 36px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 20px 24px;
}

.user-main {
  min-width: min(280px, 100%);
  flex: 1;
}

.user h1 {
  font-size: var(--text-2xl);
}

.bio {
  max-width: 60ch;
  margin-top: 4px;
  color: var(--ink-2);
  white-space: pre-line;
}

.facts {
  margin-top: 6px;
  display: flex;
  flex-wrap: wrap;
  gap: 2px 16px;
}

.facts a {
  color: var(--accent);
}
</style>
