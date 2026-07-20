<template>
  <div v-if="open" class="palette-backdrop" @mousedown.self="$emit('close')">
    <section class="command-palette" role="dialog" aria-modal="true" aria-label="快速命令">
      <label class="palette-search">
        <Search :size="19" />
        <input ref="input" v-model="query" placeholder="搜索笔记或输入命令..." @keydown="handleKeydown" />
        <kbd>Esc</kbd>
      </label>
      <div class="palette-results">
        <button
          v-for="(item, index) in results"
          :key="item.key"
          :class="{ active: index === selectedIndex }"
          @mouseenter="selectedIndex = index"
          @click="run(item)"
        >
          <span class="palette-item-icon">
            <FilePlus2 v-if="item.type === 'new'" :size="17" />
            <Network v-else-if="item.type === 'graph'" :size="17" />
            <Download v-else-if="item.type === 'export'" :size="17" />
            <Upload v-else-if="item.type === 'import'" :size="17" />
            <FileText v-else :size="17" />
          </span>
          <span><strong>{{ item.label }}</strong><small>{{ item.description }}</small></span>
          <CornerDownLeft v-if="index === selectedIndex" :size="15" />
        </button>
        <p v-if="!results.length">没有找到匹配项</p>
      </div>
      <footer><span><kbd>↑</kbd><kbd>↓</kbd> 选择</span><span><kbd>Enter</kbd> 打开</span></footer>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { CornerDownLeft, Download, FilePlus2, FileText, Network, Search, Upload } from '@lucide/vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  notes: { type: Array, required: true },
})
const emit = defineEmits(['close', 'create-note', 'show-graph', 'export', 'import', 'open-note'])

const query = ref('')
const selectedIndex = ref(0)
const input = ref(null)

const commands = [
  { key: 'new', type: 'new', label: '新建笔记', description: '创建一篇空白 Markdown 笔记' },
  { key: 'graph', type: 'graph', label: '打开知识图谱', description: '查看全部笔记的连接关系' },
  { key: 'export', type: 'export', label: '导出本地备份', description: '下载包含全部笔记的 JSON 文件' },
  { key: 'import', type: 'import', label: '导入笔记', description: '支持 Markdown、TXT 与 NoteGraph 备份' },
]

const results = computed(() => {
  const keyword = query.value.trim().toLocaleLowerCase()
  const noteItems = props.notes.map((note) => ({
    key: `note:${note.id}`,
    type: 'note',
    id: note.id,
    label: note.title,
    description: `${note.folder || '未分类'} · ${(note.tags || []).map((tag) => `#${tag}`).join(' ') || '无标签'}`,
  }))
  if (!keyword) return [...commands, ...noteItems.slice(0, 8)]
  return [...commands, ...noteItems].filter((item) =>
    `${item.label} ${item.description}`.toLocaleLowerCase().includes(keyword),
  ).slice(0, 12)
})

watch(
  () => props.open,
  (isOpen) => {
    if (!isOpen) return
    query.value = ''
    selectedIndex.value = 0
    nextTick(() => input.value?.focus())
  },
)

watch(results, () => {
  selectedIndex.value = Math.min(selectedIndex.value, Math.max(0, results.value.length - 1))
})

function run(item) {
  if (!item) return
  if (item.type === 'new') emit('create-note')
  if (item.type === 'graph') emit('show-graph')
  if (item.type === 'export') emit('export')
  if (item.type === 'import') emit('import')
  if (item.type === 'note') emit('open-note', item.id)
  emit('close')
}

function handleKeydown(event) {
  if (event.key === 'Escape') emit('close')
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    selectedIndex.value = (selectedIndex.value + 1) % results.value.length
  }
  if (event.key === 'ArrowUp') {
    event.preventDefault()
    selectedIndex.value = (selectedIndex.value - 1 + results.value.length) % results.value.length
  }
  if (event.key === 'Enter') {
    event.preventDefault()
    run(results.value[selectedIndex.value])
  }
}
</script>
