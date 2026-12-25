<template>
  <div class="guide">
    <p v-if="!secret" class="meta">把下面的“你的密钥”换成创建时给你的那一串。</p>
    <template v-for="item in examples" :key="item.name">
      <h3>{{ item.name }}</h3>
      <div class="code">
        <pre><code>{{ item.code }}</code></pre>
        <button type="button" :aria-label="`复制 ${item.name} 的配置`" @click="copy(item.code)">
          <Copy :size="16" aria-hidden="true" />
        </button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Copy } from '@lucide/vue'
import { toast } from '../../components/ui/toast'

const props = defineProps({
  endpoint: { type: String, required: true },
  secret: { type: String, default: '' },
})

const key = computed(() => props.secret || '你的密钥')
const headers = computed(() => ({ Authorization: `Bearer ${key.value}` }))
const json = (value) => JSON.stringify(value, null, 2)

const examples = computed(() => [
  {
    name: 'Claude Code',
    code: `claude mcp add --transport http yuexiaxue ${props.endpoint} --header "Authorization: Bearer ${key.value}"`,
  },
  {
    name: 'Cursor（~/.cursor/mcp.json）',
    code: json({ mcpServers: { yuexiaxue: { url: props.endpoint, headers: headers.value } } }),
  },
  {
    name: '其他支持远程 MCP 的程序',
    code: `类型：Streamable HTTP\n地址：${props.endpoint}\n请求头：Authorization: Bearer ${key.value}`,
  },
])

const copy = async (text) => {
  try {
    await navigator.clipboard.writeText(text)
    toast.success('已复制')
  } catch {
    toast.info('浏览器不允许自动复制，请手动选中复制')
  }
}
</script>

<style scoped>
.guide {
  margin-top: 14px;
}

h3 {
  margin: 18px 0 8px;
  font-size: var(--text-md);
}

.code {
  position: relative;
}

pre {
  margin: 0;
  padding: 14px 48px 14px 14px;
  overflow-x: auto;
  border-radius: var(--radius-sm);
  background: var(--surface-2);
  font-size: var(--text-xs);
  line-height: 1.7;
}

code {
  font-family: var(--font-mono);
}

.code button {
  position: absolute;
  top: 6px;
  right: 6px;
  width: 34px;
  height: 34px;
  border: 0;
  border-radius: var(--radius-sm);
  display: grid;
  place-items: center;
  background: var(--surface);
  color: var(--ink-2);
}
</style>
