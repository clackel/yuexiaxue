<template>
  <canvas ref="canvas" class="snow" aria-hidden="true" />
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

const canvas = ref(null)
let frame = 0
let observers = []

onMounted(() => {
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const el = canvas.value
  const context = el.getContext('2d')
  if (!context) return

  let width = 0
  let height = 0
  let flakes = []
  let previous = 0

  const resize = () => {
    const ratio = Math.min(window.devicePixelRatio || 1, 2)
    width = el.clientWidth
    height = el.clientHeight
    el.width = width * ratio
    el.height = height * ratio
    context.setTransform(ratio, 0, 0, ratio, 0, 0)
    context.fillStyle = '#fff'
    // 按面积决定数量，手机上更少
    const count = Math.round(Math.min(56, (width * height) / 7000))
    flakes = Array.from({ length: count }, () => {
      const depth = Math.random()
      return {
        x: Math.random() * width,
        y: Math.random() * height,
        r: 0.8 + depth * 2.2,
        speed: 12 + depth * 26,
        drift: 6 + Math.random() * 12,
        phase: Math.random() * Math.PI * 2,
        alpha: 0.45 + depth * 0.5,
      }
    })
  }

  const draw = (now) => {
    const seconds = Math.min((now - previous) / 1000, 0.05)
    previous = now
    context.clearRect(0, 0, width, height)
    for (const flake of flakes) {
      flake.y += flake.speed * seconds
      flake.phase += seconds * 0.7
      if (flake.y > height + 4) {
        flake.y = -4
        flake.x = Math.random() * width
      }
      context.globalAlpha = flake.alpha
      context.beginPath()
      context.arc(flake.x + Math.sin(flake.phase) * flake.drift, flake.y, flake.r, 0, Math.PI * 2)
      context.fill()
    }
    frame = requestAnimationFrame(draw)
  }

  const start = () => {
    cancelAnimationFrame(frame)
    previous = performance.now()
    frame = requestAnimationFrame(draw)
  }

  const resizeObserver = new ResizeObserver(resize)
  resizeObserver.observe(el)
  // 滚出屏幕后停止绘制，省电
  const visibility = new IntersectionObserver(([entry]) =>
    entry.isIntersecting ? start() : cancelAnimationFrame(frame)
  )
  visibility.observe(el)
  observers = [resizeObserver, visibility]
})

onBeforeUnmount(() => {
  cancelAnimationFrame(frame)
  observers.forEach((observer) => observer.disconnect())
})
</script>

<style scoped>
.snow {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}
</style>
