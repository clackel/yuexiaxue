import { ref } from 'vue'
import { useRoute } from 'vue-router'
import { articleApi } from '../api'
import { toast } from '../components/ui/toast'
import { useUser } from './useUser'

/** 点赞和收藏：未登录先弹登录框，成功后直接更新传入的 article */
export function useArticleActions(article) {
  const route = useRoute()
  const { token, openAuth } = useUser()
  const liking = ref(false)
  const bookmarking = ref(false)

  const run = async (busy, action) => {
    if (!token.value) {
      openAuth('login', route.fullPath)
      return
    }
    if (busy.value) return
    busy.value = true
    try {
      await action()
    } catch {
      // 错误提示由 request.js 统一弹出
    } finally {
      busy.value = false
    }
  }

  const toggleLike = () =>
    run(liking, async () => {
      const data = await articleApi.toggleLike(article.value.id)
      article.value = { ...article.value, likedByMe: data.liked, likeCount: data.likeCount }
    })

  const toggleBookmark = () =>
    run(bookmarking, async () => {
      const data = await articleApi.toggleBookmark(article.value.id)
      article.value = { ...article.value, bookmarkedByMe: data.bookmarked, bookmarkCount: data.bookmarkCount }
      toast.success(data.bookmarked ? '已收藏，可以在个人菜单里找到' : '已取消收藏')
    })

  return { liking, bookmarking, toggleLike, toggleBookmark }
}
