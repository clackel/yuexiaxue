<template>
  <div class="page">
    <header class="page-head">
      <h1>小工具</h1>
      <p>都在你的浏览器里运行，不用登录，图片和数据不会上传。</p>
    </header>
    <ul class="tools">
      <li v-for="tool in tools" :key="tool.name">
        <RouterLink :to="`/tools/${tool.name}`">
          <component :is="tool.icon" :size="26" :stroke-width="1.75" aria-hidden="true" />
          <span>
            <b>{{ tool.title }}</b>
            <small>{{ tool.summary }}</small>
          </span>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>

<script setup>
import { usePageTitle } from '../composables/usePageTitle'
import { tools } from '../tools/registry'

usePageTitle('小工具')
</script>

<style scoped>
.tools {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(320px, 100%), 1fr));
  gap: 16px;
}

.tools a {
  height: 100%;
  padding: 22px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: flex;
  align-items: center;
  gap: 18px;
  background: var(--surface);
}

.tools a:hover {
  border-color: var(--accent);
}

.tools a:focus-visible {
  border-radius: var(--radius);
}

.tools svg {
  flex: none;
  color: var(--accent);
}

.tools span {
  display: grid;
}

.tools b {
  font-size: 17px;
  font-weight: 600;
}

.tools small {
  color: var(--ink-2);
  font-size: var(--text-sm);
}

@media (max-width: 620px) {
  .tools {
    gap: 10px;
  }

  .tools a {
    padding: 16px;
  }
}
</style>
