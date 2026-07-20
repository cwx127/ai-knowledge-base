<template>
  <aside class="sidebar" :class="{ 'sidebar-mobile-open': mobileOpen }">
    <div class="brand-row">
      <button class="brand" type="button" @click="$emit('set-filter', 'all')">
        <span class="brand-mark"><Share2 :size="18" /></span>
        <span>
          <strong>NoteGraph</strong>
          <small>本地知识库</small>
        </span>
      </button>
      <button class="icon-button sidebar-close" type="button" title="关闭侧栏" @click="$emit('close-mobile')">
        <X :size="18" />
      </button>
    </div>

    <button class="primary-action" type="button" @click="$emit('create-note')">
      <Plus :size="17" />
      新建笔记
      <kbd>Ctrl N</kbd>
    </button>

    <label class="search-field">
      <Search :size="16" />
      <input
        :value="searchQuery"
        type="search"
        placeholder="搜索标题、正文或标签"
        @input="$emit('update:search-query', $event.target.value)"
      />
      <span v-if="searchQuery" class="search-count">{{ filteredNotes.length }}</span>
    </label>

    <nav class="sidebar-nav" aria-label="知识库视图">
      <button :class="{ active: currentView === 'notes' && activeFilter === 'all' }" @click="$emit('set-filter', 'all')">
        <Files :size="17" />
        <span>全部笔记</span>
        <b>{{ notes.length }}</b>
      </button>
      <button :class="{ active: currentView === 'graph' }" @click="$emit('show-graph')">
        <Network :size="17" />
        <span>知识图谱</span>
      </button>
      <button :class="{ active: currentView === 'notes' && activeFilter === 'pinned' }" @click="$emit('set-filter', 'pinned')">
        <Star :size="17" />
        <span>收藏笔记</span>
        <b>{{ pinnedCount }}</b>
      </button>
      <button :class="{ active: currentView === 'notes' && activeFilter === 'recent' }" @click="$emit('set-filter', 'recent')">
        <Clock3 :size="17" />
        <span>最近编辑</span>
      </button>
    </nav>

    <div class="folder-section">
      <div class="section-label">
        <span>文件夹</span>
        <FolderClosed :size="14" />
      </div>
      <button
        v-for="folder in folders"
        :key="folder.name"
        class="folder-row"
        :class="{ active: activeFilter === `folder:${folder.name}` && currentView === 'notes' }"
        @click="$emit('set-filter', `folder:${folder.name}`)"
      >
        <Folder :size="16" />
        <span>{{ folder.name }}</span>
        <b>{{ folder.count }}</b>
      </button>
    </div>

    <div class="note-list-wrap">
      <div class="section-label">
        <span>{{ listTitle }}</span>
        <ArrowDownAZ :size="14" />
      </div>
      <div class="note-list">
        <button
          v-for="note in filteredNotes"
          :key="note.id"
          class="note-row"
          :class="{ active: note.id === activeNoteId && currentView === 'notes' }"
          @click="$emit('select-note', note.id)"
        >
          <span class="note-row-title">
            <Star v-if="note.pinned" :size="13" fill="currentColor" />
            {{ note.title || '未命名笔记' }}
          </span>
          <span class="note-row-meta">
            <span>{{ note.folder || '未分类' }}</span>
            <time>{{ formatRelativeTime(note.updatedAt) }}</time>
          </span>
        </button>

        <div v-if="!filteredNotes.length" class="empty-list">
          <SearchX :size="22" />
          <span>没有匹配的笔记</span>
        </div>
      </div>
    </div>

    <div class="storage-status">
      <Database :size="15" />
      <span>IndexedDB 已连接</span>
      <i aria-label="连接正常"></i>
    </div>
  </aside>
  <button v-if="mobileOpen" class="mobile-scrim" aria-label="关闭侧栏" @click="$emit('close-mobile')"></button>
</template>

<script setup>
import { computed } from 'vue'
import {
  ArrowDownAZ,
  Clock3,
  Database,
  Files,
  Folder,
  FolderClosed,
  Network,
  Plus,
  Search,
  SearchX,
  Share2,
  Star,
  X,
} from '@lucide/vue'
import { formatRelativeTime } from '../utils/knowledge'

const props = defineProps({
  notes: { type: Array, required: true },
  activeNoteId: { type: String, default: null },
  activeFilter: { type: String, default: 'all' },
  searchQuery: { type: String, default: '' },
  currentView: { type: String, default: 'notes' },
  mobileOpen: { type: Boolean, default: false },
})

defineEmits([
  'create-note',
  'select-note',
  'set-filter',
  'show-graph',
  'update:search-query',
  'close-mobile',
])

const pinnedCount = computed(() => props.notes.filter((note) => note.pinned).length)

const folders = computed(() => {
  const counts = new Map()
  props.notes.forEach((note) => {
    const folder = note.folder || '未分类'
    counts.set(folder, (counts.get(folder) || 0) + 1)
  })
  return [...counts.entries()]
    .map(([name, count]) => ({ name, count }))
    .sort((a, b) => a.name.localeCompare(b.name, 'zh-CN'))
})

const filteredNotes = computed(() => {
  const query = props.searchQuery.trim().toLocaleLowerCase()
  let result = [...props.notes]

  if (props.activeFilter === 'pinned') result = result.filter((note) => note.pinned)
  if (props.activeFilter === 'recent') result = result.sort((a, b) => b.updatedAt - a.updatedAt).slice(0, 12)
  if (props.activeFilter.startsWith('folder:')) {
    const folder = props.activeFilter.slice(7)
    result = result.filter((note) => (note.folder || '未分类') === folder)
  }

  if (query) {
    result = result.filter((note) =>
      [note.title, note.content, note.folder, ...(note.tags || [])]
        .join(' ')
        .toLocaleLowerCase()
        .includes(query),
    )
  }

  return result.sort((a, b) => b.updatedAt - a.updatedAt)
})

const listTitle = computed(() => {
  if (props.searchQuery) return '搜索结果'
  if (props.activeFilter === 'pinned') return '收藏'
  if (props.activeFilter === 'recent') return '最近'
  if (props.activeFilter.startsWith('folder:')) return props.activeFilter.slice(7)
  return '笔记'
})
</script>
