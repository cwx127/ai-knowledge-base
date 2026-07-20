<template>
  <section v-if="note" class="note-workspace">
    <header class="note-header">
      <div class="note-title-block">
        <input
          class="note-title-input"
          :value="note.title"
          aria-label="笔记标题"
          placeholder="未命名笔记"
          @input="updateField('title', $event.target.value)"
        />
        <div class="note-meta-line">
          <label class="folder-input">
            <Folder :size="13" />
            <input
              :value="note.folder"
              aria-label="文件夹"
              placeholder="未分类"
              @change="updateField('folder', $event.target.value || '未分类')"
            />
          </label>
          <span class="save-state" :class="saveState">
            <LoaderCircle v-if="saveState === 'saving'" :size="13" />
            <CloudOff v-else-if="saveState === 'error'" :size="13" />
            <Check v-else :size="13" />
            {{ saveLabel }}
          </span>
          <span>{{ wordCount }} 字</span>
        </div>
      </div>

      <div class="note-actions">
        <button class="icon-button" type="button" :title="note.pinned ? '取消收藏' : '收藏笔记'" @click="updateField('pinned', !note.pinned)">
          <Star :size="18" :fill="note.pinned ? 'currentColor' : 'none'" />
        </button>
        <button class="icon-button" type="button" title="导出当前 Markdown" @click="$emit('export-note')">
          <FileDown :size="18" />
        </button>
        <button class="icon-button danger" type="button" title="删除笔记" @click="$emit('delete-note')">
          <Trash2 :size="18" />
        </button>
      </div>
    </header>

    <div v-if="duplicateTitle" class="workspace-warning">
      <TriangleAlert :size="15" />
      存在同名笔记，双向链接可能无法准确定位。建议修改标题。
    </div>

    <div class="editor-toolbar">
      <div class="format-tools" aria-label="Markdown 格式工具">
        <button class="icon-button" type="button" title="粗体" @click="wrapSelection('**', '**', '重点内容')"><Bold :size="17" /></button>
        <button class="icon-button" type="button" title="斜体" @click="wrapSelection('*', '*', '强调内容')"><Italic :size="17" /></button>
        <button class="icon-button" type="button" title="二级标题" @click="prefixSelection('## ')"><Heading2 :size="17" /></button>
        <button class="icon-button" type="button" title="无序列表" @click="prefixSelection('- ')"><List :size="17" /></button>
        <button class="icon-button" type="button" title="代码" @click="wrapSelection('`', '`', 'code')"><Code2 :size="17" /></button>
        <button class="icon-button" type="button" title="双向链接" @click="wrapSelection('[[', ']]', '笔记标题')"><Link2 :size="17" /></button>
      </div>

      <div class="mode-switch" aria-label="编辑模式">
        <button :class="{ active: mode === 'edit' }" @click="$emit('change-mode', 'edit')">编辑</button>
        <button :class="{ active: mode === 'split' }" @click="$emit('change-mode', 'split')">分栏</button>
        <button :class="{ active: mode === 'preview' }" @click="$emit('change-mode', 'preview')">预览</button>
      </div>
    </div>

    <div class="editor-surface" :class="`mode-${mode}`">
      <div v-show="mode !== 'preview'" class="markdown-editor-pane">
        <textarea
          ref="editor"
          :value="note.content"
          spellcheck="false"
          aria-label="Markdown 编辑器"
          @input="updateContent($event.target.value)"
          @keydown.tab.prevent="insertTab"
        ></textarea>
      </div>
      <article
        v-show="mode !== 'edit'"
        class="markdown-preview markdown-body"
        @click="handlePreviewClick"
        v-html="previewHtml"
      ></article>
    </div>

    <footer class="note-footer">
      <div class="tag-list">
        <Tag :size="14" />
        <button v-for="tag in note.tags" :key="tag" type="button" @click="$emit('search-tag', tag)">#{{ tag }}</button>
        <span v-if="!note.tags.length">在正文中输入 #标签</span>
      </div>
      <span class="updated-time">最后编辑：{{ formattedUpdatedAt }}</span>
    </footer>
  </section>

  <section v-else class="empty-workspace">
    <FileQuestion :size="42" />
    <h2>还没有笔记</h2>
    <p>创建第一篇笔记，开始搭建你的知识网络。</p>
    <button class="primary-action compact" type="button" @click="$emit('create-note')"><Plus :size="17" />新建笔记</button>
  </section>
</template>

<script setup>
import { computed, nextTick, ref } from 'vue'
import {
  Bold,
  Check,
  CloudOff,
  Code2,
  FileDown,
  FileQuestion,
  Folder,
  Heading2,
  Italic,
  Link2,
  List,
  LoaderCircle,
  Plus,
  Star,
  Tag,
  Trash2,
  TriangleAlert,
} from '@lucide/vue'
import { countWords, renderMarkdown } from '../utils/knowledge'

const props = defineProps({
  note: { type: Object, default: null },
  notes: { type: Array, required: true },
  mode: { type: String, default: 'split' },
  saveState: { type: String, default: 'saved' },
  duplicateTitle: { type: Boolean, default: false },
})

const emit = defineEmits([
  'update-note',
  'change-mode',
  'open-link',
  'export-note',
  'delete-note',
  'create-note',
  'search-tag',
])

const editor = ref(null)
const wordCount = computed(() => countWords(props.note?.content || ''))
const previewHtml = computed(() => renderMarkdown(props.note?.content || '', props.notes))
const saveLabel = computed(() => ({ saving: '正在保存', error: '保存失败', saved: '已保存到本地' })[props.saveState])
const formattedUpdatedAt = computed(() =>
  props.note
    ? new Intl.DateTimeFormat('zh-CN', {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
      }).format(props.note.updatedAt)
    : '',
)

function updateField(field, value) {
  emit('update-note', { [field]: value })
}

function updateContent(content) {
  emit('update-note', { content })
}

function replaceSelection(before, after, fallback, prefixOnly = false) {
  const textarea = editor.value
  if (!textarea) return
  const start = textarea.selectionStart
  const end = textarea.selectionEnd
  const selected = textarea.value.slice(start, end) || fallback
  const replacement = prefixOnly ? `${before}${selected}` : `${before}${selected}${after}`
  const content = `${textarea.value.slice(0, start)}${replacement}${textarea.value.slice(end)}`
  updateContent(content)
  nextTick(() => {
    textarea.focus()
    const offset = prefixOnly ? before.length : before.length
    textarea.setSelectionRange(start + offset, start + offset + selected.length)
  })
}

function wrapSelection(before, after, fallback) {
  replaceSelection(before, after, fallback)
}

function prefixSelection(prefix) {
  replaceSelection(prefix, '', '内容', true)
}

function insertTab() {
  replaceSelection('  ', '', '', true)
}

function handlePreviewClick(event) {
  const link = event.target.closest('[data-note-title]')
  if (!link) return
  emit('open-link', link.dataset.noteTitle)
}
</script>
