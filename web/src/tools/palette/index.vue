<template>
  <div class="tool">
    <FileDrop v-if="!loaded" text="选择一张图片" @files="open" />

    <div v-show="loaded" class="board">
      <div class="picture">
        <canvas
          ref="canvas"
          role="img"
          aria-label="选中的图片，点击任意位置取色"
          @pointerdown="pick"
          @pointermove="$event.buttons && pick($event)"
        />
        <span v-if="spot" class="spot" :style="{ left: spot.left, top: spot.top, background: toHex(spot.rgb) }" />
      </div>
      <div class="side">
        <button v-if="spot" type="button" class="picked" @click="copy(toHex(spot.rgb))">
          <i :style="{ background: toHex(spot.rgb) }" />
          <span
            ><b>{{ toHex(spot.rgb) }}</b
            ><small class="meta">刚取的颜色，点一下复制</small></span
          >
        </button>
        <p v-else class="hint">点图片上任意位置取色。</p>
        <ul class="swatches" aria-label="主要颜色">
          <li v-for="color in palette" :key="toHex(color.rgb)">
            <button
              type="button"
              :style="{ background: toHex(color.rgb), color: readableInk(color.rgb) }"
              :aria-label="`复制 ${toHex(color.rgb)}`"
              @click="copy(toHex(color.rgb))"
            >
              <b>{{ toHex(color.rgb) }}</b
              ><span>{{ Math.max(1, Math.round(color.share * 100)) }}%</span>
            </button>
          </li>
        </ul>
        <div class="buttons">
          <UiButton size="sm" @click="copy(palette.map((color) => toHex(color.rgb)).join(', '))">复制全部</UiButton>
          <UiButton size="sm" variant="ghost" @click="loaded = false">换一张</UiButton>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import UiButton from '../../components/ui/UiButton.vue'
import { toast } from '../../components/ui/toast'
import FileDrop from '../shared/FileDrop.vue'
import { extractPalette, readableInk, toHex } from './extract'

const MAX_SIDE = 1200
const canvas = ref(null)
const loaded = ref(false)
const palette = ref([])
const spot = ref(null)

const drawTo = (target, image, maxSide) => {
  const scale = Math.min(1, maxSide / Math.max(image.width, image.height))
  target.width = Math.max(1, Math.round(image.width * scale))
  target.height = Math.max(1, Math.round(image.height * scale))
  const context = target.getContext('2d', { willReadFrequently: true })
  context.drawImage(image, 0, 0, target.width, target.height)
  return context
}

const open = async ([file]) => {
  let bitmap
  try {
    bitmap = await createImageBitmap(file)
  } catch {
    toast.error('这张图打不开，换一张试试')
    return
  }
  drawTo(canvas.value, bitmap, MAX_SIDE)
  const small = document.createElement('canvas')
  const pixels = drawTo(small, bitmap, 160).getImageData(0, 0, small.width, small.height).data
  bitmap.close()
  palette.value = extractPalette(pixels)
  spot.value = null
  loaded.value = true
}

const pick = (event) => {
  const el = canvas.value
  const x = (event.offsetX / el.clientWidth) * el.width
  const y = (event.offsetY / el.clientHeight) * el.height
  if (x < 0 || y < 0 || x >= el.width || y >= el.height) return
  const [r, g, b] = el.getContext('2d').getImageData(Math.floor(x), Math.floor(y), 1, 1).data
  spot.value = { rgb: [r, g, b], left: `${(x / el.width) * 100}%`, top: `${(y / el.height) * 100}%` }
}

const copy = async (text) => {
  try {
    await navigator.clipboard.writeText(text)
    toast.success(`已复制 ${text}`)
  } catch {
    toast.error('复制失败，浏览器没有允许')
  }
}
</script>

<style scoped>
.board {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(240px, 1fr);
  align-items: start;
  gap: 28px;
}

.picture {
  position: relative;
  width: fit-content;
  max-width: 100%;
  justify-self: center;
}

.picture canvas {
  max-height: 68vh;
  border-radius: var(--radius);
  cursor: crosshair;
  touch-action: none;
}

.spot {
  position: absolute;
  width: 26px;
  height: 26px;
  border: 3px solid #fff;
  border-radius: 50%;
  box-shadow: 0 0 0 1px rgb(0 0 0 / 0.4);
  transform: translate(-50%, -50%);
  pointer-events: none;
}

.side {
  display: grid;
  gap: 16px;
}

.hint {
  color: var(--ink-2);
}

.picked {
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--surface);
  text-align: left;
}

.picked i {
  width: 48px;
  height: 48px;
  border-radius: var(--radius-sm);
}

.picked b,
.swatches b {
  font-family: var(--font-mono);
  font-weight: 500;
}

.picked small {
  display: block;
}

.swatches {
  overflow: hidden;
  border-radius: var(--radius);
}

.swatches button {
  width: 100%;
  min-height: 52px;
  padding: 0 16px;
  border: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.swatches button:focus-visible {
  border-radius: 0;
  box-shadow: inset 0 0 0 3px currentColor;
}

.buttons {
  display: flex;
  gap: 8px;
}

@media (max-width: 760px) {
  .board {
    grid-template-columns: minmax(0, 1fr);
  }

  .picture canvas {
    max-height: 46vh;
  }
}
</style>
