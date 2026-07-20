<template>
  <aside v-if="note" class="context-panel" :class="{ 'context-mobile-open': mobileOpen }">
    <header class="context-header">
      <div>
        <span>笔记上下文</span>
        <small>本地实时分析</small>
      </div>
      <button class="icon-button context-close" type="button" title="关闭上下文" @click="$emit('close-mobile')"><X :size="17" /></button>
    </header>

    <section class="context-section link-overview">
      <div class="metric"><strong>{{ outgoing.length }}</strong><span>出链</span></div>
      <div class="metric"><strong>{{ backlinks.length }}</strong><span>反链</span></div>
      <div class="metric"><strong>{{ unresolved.length }}</strong><span>待创建</span></div>
    </section>

    <section class="context-section">
      <h3><Link2 :size="15" /> 链接到</h3>
      <button
        v-for="link in outgoing"
        :key="link.title"
        class="context-link"
        :class="{ unresolved: !link.note }"
        @click="openOrCreate(link)"
      >
        <FileText :size="15" />
        <span>{{ link.title }}</span>
        <Plus v-if="!link.note" :size="14" />
        <ArrowUpRight v-else :size="14" />
      </button>
      <p v-if="!outgoing.length" class="context-empty">这篇笔记还没有链接到其他笔记。</p>
    </section>

    <section class="context-section">
      <h3><CornerDownLeft :size="15" /> 反向链接</h3>
      <button v-for="item in backlinks" :key="item.id" class="backlink-row" @click="$emit('open-note', item.id)">
        <strong>{{ item.title }}</strong>
        <span>{{ item.snippet }}</span>
      </button>
      <p v-if="!backlinks.length" class="context-empty">还没有其他笔记提到它。</p>
    </section>

    <section class="context-section">
      <h3><Sparkles :size="15" /> 相关笔记</h3>
      <button v-for="item in related" :key="item.note.id" class="related-row" @click="$emit('open-note', item.note.id)">
        <span class="related-icon"><FileText :size="15" /></span>
        <span class="related-content">
          <strong>{{ item.note.title }}</strong>
          <small>{{ item.reasons.join(' · ') }}</small>
        </span>
      </button>
      <p v-if="!related.length" class="context-empty">继续写一些内容后，本地推荐会出现在这里。</p>
    </section>

    <section class="context-section knowledge-health">
      <h3><Activity :size="15" /> 知识健康</h3>
      <div class="health-row">
        <span>当前连接度</span>
        <b>{{ connectionLabel }}</b>
      </div>
      <div class="health-track"><i :style="{ width: `${connectionScore}%` }"></i></div>
      <p>{{ healthHint }}</p>
    </section>
  </aside>
  <button v-if="mobileOpen" class="mobile-scrim context-scrim" aria-label="关闭上下文" @click="$emit('close-mobile')"></button>
</template>

<script setup>
import { computed } from 'vue'
import {
  Activity,
  ArrowUpRight,
  CornerDownLeft,
  FileText,
  Link2,
  Plus,
  Sparkles,
  X,
} from '@lucide/vue'
import {
  extractWikiLinks,
  findBacklinks,
  findNoteByTitle,
  recommendRelatedNotes,
} from '../utils/knowledge'

const props = defineProps({
  note: { type: Object, default: null },
  notes: { type: Array, required: true },
  mobileOpen: { type: Boolean, default: false },
})

const emit = defineEmits(['open-note', 'create-linked-note', 'close-mobile'])

const backlinks = computed(() => findBacklinks(props.notes, props.note))
const outgoing = computed(() =>
  extractWikiLinks(props.note?.content || '').map((link) => ({
    ...link,
    note: findNoteByTitle(props.notes, link.title),
  })),
)
const unresolved = computed(() => outgoing.value.filter((link) => !link.note))
const related = computed(() => recommendRelatedNotes(props.notes, props.note))
const connectionScore = computed(() => Math.min(100, (outgoing.value.length + backlinks.value.length) * 18))
const connectionLabel = computed(() => {
  if (connectionScore.value >= 72) return '连接丰富'
  if (connectionScore.value >= 36) return '正在形成'
  return '连接较少'
})
const healthHint = computed(() => {
  if (unresolved.value.length) return `有 ${unresolved.value.length} 个链接目标尚未创建，可以从上方快速补全。`
  if (!outgoing.value.length) return '尝试加入一个 [[双向链接]]，让这篇笔记进入知识网络。'
  return '链接目标均已存在，当前笔记结构完整。'
})

function openOrCreate(link) {
  if (link.note) emit('open-note', link.note.id)
  else emit('create-linked-note', link.title)
}
</script>
