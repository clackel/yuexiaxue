import { computed, ref } from 'vue'
import { siteApi } from '../api'
import coverLarge from '../assets/cover.webp'
import coverSmall from '../assets/cover-sm.webp'
import { mediaUrl, thumbUrl } from '../utils/media'
import { useTheme } from './useTheme'

const DEFAULTS = {
  tagline: '写点日常，画点画。',
  coverLight: '',
  coverDark: '',
  notFoundImage: '',
  emptyImage: '',
  loginImage: '',
  snow: true,
}

// 模块级单例：站点外观由管理员在后台设置，整个应用只加载一次
const settings = ref({ ...DEFAULTS })
let loading = null

function applySite(data) {
  settings.value = { ...DEFAULTS, ...Object.fromEntries(Object.entries(data || {}).filter(([, v]) => v !== null)) }
}

async function loadSite() {
  loading ??= siteApi.settings().then(
    applySite,
    // 读取失败时用默认外观，不影响阅读
    () => {}
  )
  return loading
}

export function useSite() {
  const { effectiveTheme } = useTheme()

  /** 当前主题下的封面。只设置了一张时两个主题共用，夜里会叠一层夜色（tinted） */
  const cover = computed(() => {
    const { coverLight, coverDark } = settings.value
    const night = effectiveTheme.value === 'dark'
    const chosen = night ? coverDark || coverLight : coverLight || coverDark
    const tinted = night && !coverDark
    if (!chosen) return { src: coverLarge, srcset: `${coverSmall} 1200w, ${coverLarge} 2400w`, tinted }
    return { src: mediaUrl(chosen), srcset: `${thumbUrl(chosen, 1200)} 1200w, ${mediaUrl(chosen)} 2400w`, tinted }
  })

  return { settings, cover, loadSite, applySite }
}
