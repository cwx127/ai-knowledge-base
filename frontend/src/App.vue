<template>
  <div class="app-shell" :class="{ loading: isLoading }">
    <AppSidebar
      :notes="notes"
      :active-note-id="activeNoteId"
      :active-filter="activeFilter"
      :search-query="searchQuery"
      :current-view="currentView"
      :mobile-open="sidebarMobileOpen"
      @create-note="createNewNote"
      @select-note="selectNote"
      @set-filter="setFilter"
      @show-graph="showGraph"
      @update:search-query="searchQuery = $event"
      @close-mobile="sidebarMobileOpen = false"
    />

    <main class="main-shell">
      <header class="topbar">
        <div class="topbar-left">
          <button class="icon-button menu-toggle" type="button" title="打开侧栏" @click="sidebarMobileOpen = true">
            <PanelLeft :size="19" />
          </button>
          <div class="breadcrumb">
            <span>{{ currentView === 'graph' ? '知识网络' : activeNote?.folder || '知识库' }}</span>
            <ChevronRight :size="14" />
            <strong>{{ currentView === 'graph' ? '全局图谱' : activeNote?.title || '未选择笔记' }}</strong>
          </div>
        </div>

        <div class="topbar-actions">
          <span class="local-badge"><ShieldCheck :size="15" /> 仅存本地</span>
          <button class="command-trigger" type="button" title="打开快速命令" @click="paletteOpen = true">
            <Search :size="16" />
            <span>快速打开</span>
            <kbd>Ctrl K</kbd>
          </button>
          <button class="icon-button" type="button" title="导入 Markdown 或备份" @click="openImport"><Upload :size="18" /></button>
          <button class="icon-button" type="button" title="导出全部笔记" @click="exportBackup"><Download :size="18" /></button>
          <button class="icon-button" type="button" :title="theme === 'dark' ? '切换浅色主题' : '切换深色主题'" @click="toggleTheme">
            <Sun v-if="theme === 'dark'" :size="18" />
            <Moon v-else :size="18" />
          </button>
          <button
            v-if="currentView === 'notes'"
            class="icon-button context-toggle"
            type="button"
            title="打开笔记上下文"
            @click="contextMobileOpen = true"
          >
            <PanelRight :size="18" />
          </button>
        </div>
      </header>

      <div v-if="isLoading" class="app-loading">
        <LoaderCircle :size="28" />
        <span>正在打开本地知识库...</span>
      </div>

      <div v-else class="workspace-shell">
        <KnowledgeGraph
          v-if="currentView === 'graph'"
          :notes="notes"
          :active-note-id="activeNoteId"
          @open-note="selectNote"
        />

        <template v-else>
          <NoteWorkspace
            :note="activeNote"
            :notes="notes"
            :mode="editorMode"
            :save-state="saveState"
            :duplicate-title="duplicateTitle"
            @update-note="updateActiveNote"
            @change-mode="setEditorMode"
            @open-link="openWikiLink"
            @export-note="exportCurrentNote"
            @delete-note="deleteActiveNote"
            @create-note="createNewNote"
            @search-tag="searchByTag"
          />
          <ContextPanel
            :note="activeNote"
            :notes="notes"
            :mobile-open="contextMobileOpen"
            @open-note="selectNote"
            @create-linked-note="createLinkedNote"
            @close-mobile="contextMobileOpen = false"
          />
        </template>
      </div>
    </main>

    <CommandPalette
      :open="paletteOpen"
      :notes="notes"
      @close="paletteOpen = false"
      @create-note="createNewNote"
      @show-graph="showGraph"
      @export="exportBackup"
      @import="openImport"
      @open-note="selectNote"
    />

    <input
      ref="importInput"
      class="visually-hidden"
      type="file"
      accept=".md,.markdown,.txt,.json"
      multiple
      @change="importFiles"
    />

    <Transition name="toast">
      <div v-if="toastMessage" class="toast-message" role="status">
        <CircleCheck v-if="toastType === 'success'" :size="17" />
        <TriangleAlert v-else :size="17" />
        {{ toastMessage }}
      </div>
    </Transition>
  </div>
</template>

<script setup>
import { computed, defineAsyncComponent, onBeforeUnmount, onMounted, ref } from 'vue'
import {
  ChevronRight,
  CircleCheck,
  Download,
  LoaderCircle,
  Moon,
  PanelLeft,
  PanelRight,
  Search,
  ShieldCheck,
  Sun,
  TriangleAlert,
  Upload,
} from '@lucide/vue'
import AppSidebar from './components/AppSidebar.vue'
import CommandPalette from './components/CommandPalette.vue'
import ContextPanel from './components/ContextPanel.vue'
import NoteWorkspace from './components/NoteWorkspace.vue'
import {
  createEmptyNote,
  ensureSeedData,
  listNotes,
  removeNote,
  saveNote,
  saveNotes,
} from './db'
import { extractTags, findNoteByTitle, normalizeTitle } from './utils/knowledge'

const KnowledgeGraph = defineAsyncComponent(() => import('./components/KnowledgeGraph.vue'))

const notes = ref([])
const activeNoteId = ref(null)
const currentView = ref(new URLSearchParams(window.location.search).get('view') === 'graph' ? 'graph' : 'notes')
const activeFilter = ref('all')
const searchQuery = ref('')
const editorMode = ref(localStorage.getItem('notegraph:editor-mode') || 'split')
const theme = ref(localStorage.getItem('notegraph:theme') || 'light')
const saveState = ref('saved')
const isLoading = ref(true)
const paletteOpen = ref(false)
const sidebarMobileOpen = ref(false)
const contextMobileOpen = ref(false)
const importInput = ref(null)
const toastMessage = ref('')
const toastType = ref('success')
const saveTimers = new Map()
let toastTimer = null

const activeNote = computed(() => notes.value.find((note) => note.id === activeNoteId.value) || null)
const duplicateTitle = computed(() => {
  if (!activeNote.value) return false
  const title = normalizeTitle(activeNote.value.title)
  return notes.value.filter((note) => normalizeTitle(note.title) === title).length > 1
})

function setTheme(value) {
  theme.value = value
  document.documentElement.dataset.theme = value
  localStorage.setItem('notegraph:theme', value)
}

function toggleTheme() {
  setTheme(theme.value === 'dark' ? 'light' : 'dark')
}

function setEditorMode(mode) {
  editorMode.value = mode
  localStorage.setItem('notegraph:editor-mode', mode)
}

function setFilter(filter) {
  activeFilter.value = filter
  currentView.value = 'notes'
  sidebarMobileOpen.value = false
}

function showGraph() {
  currentView.value = 'graph'
  sidebarMobileOpen.value = false
  contextMobileOpen.value = false
}

function selectNote(id) {
  if (!notes.value.some((note) => note.id === id)) return
  activeNoteId.value = id
  currentView.value = 'notes'
  sidebarMobileOpen.value = false
  contextMobileOpen.value = false
}

function uniqueTitle(baseTitle) {
  const base = baseTitle.trim() || '未命名笔记'
  const usedTitles = new Set(notes.value.map((note) => normalizeTitle(note.title)))
  if (!usedTitles.has(normalizeTitle(base))) return base
  let index = 2
  while (usedTitles.has(normalizeTitle(`${base} ${index}`))) index += 1
  return `${base} ${index}`
}

async function createNewNote(title = '未命名笔记', options = {}) {
  const finalTitle = uniqueTitle(typeof title === 'string' ? title : '未命名笔记')
  const note = createEmptyNote(finalTitle, options.folder || '未分类')
  if (options.content) note.content = options.content
  note.tags = extractTags(note.content)
  notes.value.unshift(note)
  activeNoteId.value = note.id
  currentView.value = 'notes'
  activeFilter.value = 'all'
  searchQuery.value = ''
  await saveNote(note)
  showToast(`已创建“${note.title}”`)
  return note
}

async function createLinkedNote(title) {
  const existing = findNoteByTitle(notes.value, title)
  if (existing) return selectNote(existing.id)
  return createNewNote(title, { content: `# ${title}\n\n从 [[${activeNote.value?.title || '知识库'}]] 创建。` })
}

function openWikiLink(title) {
  const target = findNoteByTitle(notes.value, title)
  if (target) selectNote(target.id)
  else createLinkedNote(title)
}

function updateActiveNote(patch) {
  const index = notes.value.findIndex((note) => note.id === activeNoteId.value)
  if (index < 0) return
  const previous = notes.value[index]
  const content = patch.content ?? previous.content
  const updated = {
    ...previous,
    ...patch,
    tags: patch.content !== undefined ? extractTags(content) : previous.tags,
    updatedAt: Date.now(),
  }
  notes.value.splice(index, 1, updated)
  scheduleSave(updated)
}

function scheduleSave(note) {
  saveState.value = 'saving'
  clearTimeout(saveTimers.get(note.id))
  const timer = setTimeout(async () => {
    try {
      await saveNote(note)
      if (activeNoteId.value === note.id) saveState.value = 'saved'
    } catch (error) {
      console.error(error)
      if (activeNoteId.value === note.id) saveState.value = 'error'
      showToast('保存失败，请先导出备份后重试', 'error')
    } finally {
      saveTimers.delete(note.id)
    }
  }, 450)
  saveTimers.set(note.id, timer)
}

async function persistActiveNote() {
  if (!activeNote.value) return
  clearTimeout(saveTimers.get(activeNote.value.id))
  saveTimers.delete(activeNote.value.id)
  try {
    await saveNote(activeNote.value)
    saveState.value = 'saved'
    showToast('笔记已保存')
  } catch (error) {
    console.error(error)
    saveState.value = 'error'
    showToast('保存失败', 'error')
  }
}

async function deleteActiveNote() {
  const note = activeNote.value
  if (!note || !window.confirm(`确定删除“${note.title}”吗？此操作无法撤销。`)) return
  clearTimeout(saveTimers.get(note.id))
  saveTimers.delete(note.id)
  const index = notes.value.findIndex((item) => item.id === note.id)
  await removeNote(note.id)
  notes.value.splice(index, 1)
  activeNoteId.value = notes.value[Math.min(index, notes.value.length - 1)]?.id || null
  showToast('笔记已删除')
}

function searchByTag(tag) {
  searchQuery.value = `#${tag}`
  activeFilter.value = 'all'
}

function openImport() {
  importInput.value?.click()
}

async function importFiles(event) {
  const files = [...(event.target.files || [])]
  if (!files.length) return
  const imported = []
  const importedTitles = new Set(notes.value.map((note) => normalizeTitle(note.title)))

  function uniqueImportedTitle(rawTitle) {
    const base = String(rawTitle || '导入笔记').trim() || '导入笔记'
    if (!importedTitles.has(normalizeTitle(base))) {
      importedTitles.add(normalizeTitle(base))
      return base
    }
    let index = 2
    while (importedTitles.has(normalizeTitle(`${base} ${index}`))) index += 1
    const result = `${base} ${index}`
    importedTitles.add(normalizeTitle(result))
    return result
  }

  try {
    for (const file of files) {
      const text = await file.text()
      if (file.name.toLocaleLowerCase().endsWith('.json')) {
        const parsed = JSON.parse(text)
        const sourceNotes = Array.isArray(parsed) ? parsed : parsed.notes
        if (!Array.isArray(sourceNotes)) throw new Error(`${file.name} 不是有效的 NoteGraph 备份`)

        for (const source of sourceNotes) {
          const title = uniqueImportedTitle(source.title)
          const now = Date.now()
          imported.push({
            id: crypto.randomUUID(),
            title,
            folder: String(source.folder || '导入'),
            tags: Array.isArray(source.tags) ? source.tags.map(String) : extractTags(String(source.content || '')),
            pinned: Boolean(source.pinned),
            content: String(source.content || `# ${title}`),
            createdAt: Number(source.createdAt) || now,
            updatedAt: now,
          })
        }
      } else {
        const rawTitle = file.name.replace(/\.(md|markdown|txt)$/i, '')
        const title = uniqueImportedTitle(rawTitle)
        const now = Date.now()
        imported.push({
          id: crypto.randomUUID(),
          title,
          folder: '导入',
          tags: extractTags(text),
          pinned: false,
          content: text || `# ${title}`,
          createdAt: now,
          updatedAt: now,
        })
      }
    }

    await saveNotes(imported)
    notes.value = [...imported, ...notes.value].sort((a, b) => b.updatedAt - a.updatedAt)
    if (imported[0]) selectNote(imported[0].id)
    showToast(`成功导入 ${imported.length} 篇笔记`)
  } catch (error) {
    console.error(error)
    showToast(error.message || '导入失败，请检查文件格式', 'error')
  } finally {
    event.target.value = ''
  }
}

function downloadFile(content, filename, type) {
  const blob = new Blob([content], { type })
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

function safeFilename(value) {
  return value.replace(/[\\/:*?"<>|]/g, '-').slice(0, 80) || '未命名笔记'
}

function exportBackup() {
  const payload = JSON.stringify(
    {
      app: 'NoteGraph',
      version: 1,
      exportedAt: new Date().toISOString(),
      notes: notes.value,
    },
    null,
    2,
  )
  const date = new Date().toISOString().slice(0, 10)
  downloadFile(payload, `notegraph-backup-${date}.json`, 'application/json;charset=utf-8')
  showToast(`已导出 ${notes.value.length} 篇笔记`)
}

function exportCurrentNote() {
  if (!activeNote.value) return
  downloadFile(activeNote.value.content, `${safeFilename(activeNote.value.title)}.md`, 'text/markdown;charset=utf-8')
  showToast('Markdown 已导出')
}

function showToast(message, type = 'success') {
  toastMessage.value = message
  toastType.value = type
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    toastMessage.value = ''
  }, 2600)
}

function handleKeyboard(event) {
  const modifier = event.ctrlKey || event.metaKey
  if (modifier && event.key.toLocaleLowerCase() === 'k') {
    event.preventDefault()
    paletteOpen.value = !paletteOpen.value
  }
  if (modifier && event.key.toLocaleLowerCase() === 'n') {
    event.preventDefault()
    createNewNote()
  }
  if (modifier && event.key.toLocaleLowerCase() === 's') {
    event.preventDefault()
    persistActiveNote()
  }
  if (modifier && event.shiftKey && event.key.toLocaleLowerCase() === 'g') {
    event.preventDefault()
    showGraph()
  }
  if (event.key === 'Escape') {
    paletteOpen.value = false
    sidebarMobileOpen.value = false
    contextMobileOpen.value = false
  }
}

onMounted(async () => {
  setTheme(theme.value)
  window.addEventListener('keydown', handleKeyboard)
  try {
    await ensureSeedData()
    notes.value = await listNotes()
    activeNoteId.value = notes.value[0]?.id || null
  } catch (error) {
    console.error(error)
    showToast('无法打开本地数据库，请检查浏览器权限', 'error')
  } finally {
    isLoading.value = false
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeyboard)
  clearTimeout(toastTimer)
  saveTimers.forEach((timer) => clearTimeout(timer))
  notes.value.forEach((note) => saveNote(note))
})
</script>
