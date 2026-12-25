<template>
  <DropdownMenuRoot :modal="false">
    <DropdownMenuTrigger as-child>
      <slot name="trigger" />
    </DropdownMenuTrigger>
    <DropdownMenuPortal>
      <DropdownMenuContent class="menu" align="end" :side-offset="8" :collision-padding="12">
        <slot />
      </DropdownMenuContent>
    </DropdownMenuPortal>
  </DropdownMenuRoot>
</template>

<script setup>
import { DropdownMenuContent, DropdownMenuPortal, DropdownMenuRoot, DropdownMenuTrigger } from 'reka-ui'
</script>

<style>
.menu {
  z-index: 60;
  min-width: 176px;
  padding: 6px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
  box-shadow: var(--shadow-pop);
}

.menu-item {
  min-height: 40px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--ink);
  font-size: 15px;
  cursor: pointer;
  user-select: none;
}

.menu-item[data-highlighted] {
  outline: none;
  border-radius: var(--radius-sm);
  background: var(--surface-2);
  box-shadow: none;
}

.menu-item svg {
  color: var(--ink-3);
}

.menu-item .menu-mark {
  margin-left: auto;
  color: var(--accent);
}

.menu-line {
  height: 1px;
  margin: 6px 4px;
  background: var(--line);
}
</style>
