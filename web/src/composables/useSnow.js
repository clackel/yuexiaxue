import { ref } from 'vue'

const STORAGE_KEY = 'yuexiaxue-snow'

// 访客自己的飘雪开关，默认开；站长可以在外观设置里整站关闭
const snowOn = ref(localStorage.getItem(STORAGE_KEY) !== 'off')

export function useSnow() {
  const toggleSnow = () => {
    snowOn.value = !snowOn.value
    localStorage.setItem(STORAGE_KEY, snowOn.value ? 'on' : 'off')
  }
  return { snowOn, toggleSnow }
}
