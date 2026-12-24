<template>
  <footer class="footer">
    <svg class="hills" viewBox="0 0 1440 170" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
      <g fill="var(--star)">
        <circle v-for="[x, y, r] in stars" :key="x" :cx="x" :cy="y" :r="r" />
      </g>
      <path d="M0 112C180 62 380 66 590 100S1040 140 1230 96s170-30 210-24v98H0Z" fill="var(--hill-far)" />
      <g fill="var(--hill-tree)">
        <path v-for="[x, y, h] in trees" :key="x" :d="treePath(x, y, h)" />
      </g>
      <path d="M0 146c260-46 520-34 760-10s460 26 680-14v48H0Z" fill="var(--hill-near)" />
    </svg>
    <div class="footer-body">
      <div class="page footer-row">
        <p>月下雪</p>
        <nav aria-label="页脚">
          <a href="/feed.xml">RSS 订阅</a>
          <RouterLink to="/archive">归档</RouterLink>
          <RouterLink to="/tools">小工具</RouterLink>
        </nav>
      </div>
    </div>
  </footer>
</template>

<script setup>
const stars = [
  [90, 30, 1.6],
  [240, 14, 1.2],
  [420, 40, 1.4],
  [640, 22, 1.8],
  [820, 52, 1.2],
  [1010, 18, 1.5],
  [1180, 46, 1.2],
  [1360, 26, 1.7],
]
const trees = [
  [196, 92, 40],
  [222, 90, 28],
  [252, 88, 34],
  [1118, 122, 34],
  [1146, 118, 46],
  [1176, 112, 30],
]
// 三层松树
const treePath = (x, y, h) =>
  [0, 0.28, 0.56]
    .map((level) => {
      const top = y - h + h * level
      const half = h * (0.16 + level * 0.26)
      return `M${x} ${top}l${half} ${h * 0.46}h${-half * 2}Z`
    })
    .join('')
</script>

<style scoped>
.footer {
  margin-top: auto;
  padding-top: 72px;
}

.hills {
  width: 100%;
  height: clamp(110px, 12vw, 170px);
}

.footer-body {
  background: var(--hill-near);
}

.footer-row {
  padding-top: 8px;
  padding-bottom: 32px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 24px;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.footer-row p {
  color: var(--ink);
  font-weight: 600;
  letter-spacing: 0.04em;
}

.footer-row nav {
  display: flex;
  gap: 20px;
}

.footer-row a:hover {
  color: var(--accent);
}
</style>
