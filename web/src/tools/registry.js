import { AudioLines, CalendarHeart, ImageDown, Moon, Pipette, Timer } from '@lucide/vue'

/**
 * 小工具清单。加一个新工具：在本目录建一个文件夹，写好 index.vue，再在这里登记一行。
 * name 是网址的一部分（/tools/<name>），发布后不要改。
 */
export const tools = [
  {
    name: 'image-convert',
    title: '图片压缩',
    summary: '缩小图片体积，改尺寸、转格式',
    icon: ImageDown,
    component: () => import('./image-convert/index.vue'),
  },
  {
    name: 'palette',
    title: '图片取色',
    summary: '提取一张图的主色，或者点一下取色',
    icon: Pipette,
    component: () => import('./palette/index.vue'),
  },
  {
    name: 'moon-calendar',
    title: '月相日历',
    summary: '每天的月亮和农历',
    icon: Moon,
    component: () => import('./moon-calendar/index.vue'),
  },
  {
    name: 'focus-timer',
    title: '专注计时',
    summary: '计时结束时，月亮刚好圆',
    icon: Timer,
    component: () => import('./focus-timer/index.vue'),
  },
  {
    name: 'countdown',
    title: '倒数日',
    summary: '记住重要的日子，支持农历',
    icon: CalendarHeart,
    component: () => import('./countdown/index.vue'),
  },
  {
    name: 'tap-tempo',
    title: '节拍测速',
    summary: '跟着歌点几下，测出 BPM',
    icon: AudioLines,
    component: () => import('./tap-tempo/index.vue'),
  },
]

export const findTool = (name) => tools.find((tool) => tool.name === name) || null
