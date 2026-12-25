// 在页面绘制前确定白天还是夜里，避免夜里打开时先闪一下白色。逻辑与 src/composables/useTheme.js 一致。
;(function () {
  var mode = null
  try {
    mode = localStorage.getItem('yukiss-theme')
  } catch {
    // 浏览器禁用了存储，跟随系统
  }
  var dark = mode === 'dark' || (mode !== 'light' && matchMedia('(prefers-color-scheme: dark)').matches)
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
})()
