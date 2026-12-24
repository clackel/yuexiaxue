<template>
  <DropdownMenuItem
    v-for="item in themes"
    :key="item.value"
    class="menu-item"
    role="menuitemradio"
    :aria-checked="themeMode === item.value"
    @select="setTheme(item.value)"
  >
    <component :is="item.icon" :size="18" aria-hidden="true" />{{ item.text }}
    <Check v-if="themeMode === item.value" class="menu-mark" :size="18" aria-hidden="true" />
  </DropdownMenuItem>
  <div class="menu-line" />
  <DropdownMenuItem class="menu-item" role="menuitemcheckbox" :aria-checked="snowOn" @select.prevent="toggleSnow">
    <Snowflake :size="18" aria-hidden="true" />飘雪
    <Check v-if="snowOn" class="menu-mark" :size="18" aria-hidden="true" />
  </DropdownMenuItem>
</template>

<script setup>
import { Check, Moon, Snowflake, Sun, SunMoon } from '@lucide/vue'
import { DropdownMenuItem } from 'reka-ui'
import { useSnow } from '../../composables/useSnow'
import { useTheme } from '../../composables/useTheme'

const { themeMode, setTheme } = useTheme()
const { snowOn, toggleSnow } = useSnow()

const themes = [
  { value: 'system', text: '跟随系统', icon: SunMoon },
  { value: 'light', text: '白天', icon: Sun },
  { value: 'dark', text: '夜里', icon: Moon },
]
</script>
