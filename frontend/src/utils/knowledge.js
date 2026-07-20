import DOMPurify from 'dompurify'
import { marked } from 'marked'

const WIKI_LINK_PATTERN = /\[\[([^\]|#]+)(?:#[^\]|]+)?(?:\|([^\]]+))?\]\]/g
const LATIN_WORD_PATTERN = /[a-zA-Z0-9][a-zA-Z0-9_-]{1,}/g
const CHINESE_PATTERN = /[\u3400-\u9fff]{2,}/g

export function normalizeTitle(value = '') {
  return value.trim().replace(/\s+/g, ' ').toLocaleLowerCase()
}

export function extractWikiLinks(content = '') {
  const links = []
  const seen = new Set()

  for (const match of content.matchAll(WIKI_LINK_PATTERN)) {
    const title = match[1].trim()
    const key = normalizeTitle(title)
    if (!title || seen.has(key)) continue
    seen.add(key)
    links.push({ title, alias: match[2]?.trim() || title })
  }

  return links
}

export function extractTags(content = '') {
  const tags = new Set()
  const pattern = /(^|[\s，。；、(（])#([\p{L}\p{N}][\p{L}\p{N}_/-]{0,30})/gu

  for (const match of content.matchAll(pattern)) {
    tags.add(match[2])
  }

  return [...tags]
}

export function findNoteByTitle(notes, title) {
  const normalized = normalizeTitle(title)
  return notes.find((note) => normalizeTitle(note.title) === normalized)
}

export function findBacklinks(notes, activeNote) {
  if (!activeNote) return []
  const target = normalizeTitle(activeNote.title)

  return notes
    .filter((note) => note.id !== activeNote.id)
    .filter((note) => extractWikiLinks(note.content).some((link) => normalizeTitle(link.title) === target))
    .map((note) => ({
      ...note,
      snippet: makeSnippet(note.content, activeNote.title),
    }))
}

export function buildKnowledgeGraph(notes) {
  const titleMap = new Map(notes.map((note) => [normalizeTitle(note.title), note]))
  const edges = []
  const unresolved = []
  const edgeKeys = new Set()

  for (const note of notes) {
    for (const link of extractWikiLinks(note.content)) {
      const target = titleMap.get(normalizeTitle(link.title))
      if (!target) {
        unresolved.push({ sourceId: note.id, sourceTitle: note.title, targetTitle: link.title })
        continue
      }

      const key = `${note.id}:${target.id}`
      if (note.id === target.id || edgeKeys.has(key)) continue
      edgeKeys.add(key)
      edges.push({ id: key, source: note.id, target: target.id })
    }
  }

  const degree = new Map(notes.map((note) => [note.id, 0]))
  edges.forEach((edge) => {
    degree.set(edge.source, (degree.get(edge.source) || 0) + 1)
    degree.set(edge.target, (degree.get(edge.target) || 0) + 1)
  })

  return {
    nodes: notes.map((note) => ({
      id: note.id,
      label: note.title,
      folder: note.folder,
      pinned: note.pinned,
      degree: degree.get(note.id) || 0,
      orphan: (degree.get(note.id) || 0) === 0,
    })),
    edges,
    unresolved,
  }
}

function tokenize(text = '') {
  const cleaned = text
    .replace(WIKI_LINK_PATTERN, '$1')
    .replace(/[#>*`~_\-\[\](){}|]/g, ' ')
    .toLocaleLowerCase()

  const tokens = new Set(cleaned.match(LATIN_WORD_PATTERN) || [])
  const chineseChunks = cleaned.match(CHINESE_PATTERN) || []

  for (const chunk of chineseChunks) {
    if (chunk.length <= 4) tokens.add(chunk)
    for (let index = 0; index < chunk.length - 1; index += 1) {
      tokens.add(chunk.slice(index, index + 2))
    }
  }

  return tokens
}

function jaccard(left, right) {
  if (!left.size || !right.size) return 0
  let intersection = 0
  left.forEach((token) => {
    if (right.has(token)) intersection += 1
  })
  return intersection / (left.size + right.size - intersection)
}

export function recommendRelatedNotes(notes, activeNote, limit = 4) {
  if (!activeNote) return []

  const activeTokens = tokenize(`${activeNote.title} ${activeNote.content}`)
  const activeTags = new Set(activeNote.tags || [])
  const outgoing = new Set(extractWikiLinks(activeNote.content).map((link) => normalizeTitle(link.title)))

  return notes
    .filter((note) => note.id !== activeNote.id)
    .map((note) => {
      const noteTags = new Set(note.tags || [])
      const sharedTags = [...activeTags].filter((tag) => noteTags.has(tag))
      const lexicalScore = jaccard(activeTokens, tokenize(`${note.title} ${note.content}`))
      const directlyLinked = outgoing.has(normalizeTitle(note.title))
      const linksBack = extractWikiLinks(note.content).some(
        (link) => normalizeTitle(link.title) === normalizeTitle(activeNote.title),
      )
      const score = lexicalScore * 5 + sharedTags.length * 1.5 + (directlyLinked ? 3 : 0) + (linksBack ? 2 : 0)
      const reasons = []
      if (directlyLinked || linksBack) reasons.push('双向链接')
      if (sharedTags.length) reasons.push(`共同标签 #${sharedTags[0]}`)
      if (!reasons.length && lexicalScore > 0.03) reasons.push('内容主题相近')

      return { note, score, reasons }
    })
    .filter((item) => item.score > 0.12)
    .sort((a, b) => b.score - a.score)
    .slice(0, limit)
}

function escapeHtml(value = '') {
  return value
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;')
}

export function renderMarkdown(content = '', notes = []) {
  const titleSet = new Set(notes.map((note) => normalizeTitle(note.title)))
  const withWikiLinks = content.replace(WIKI_LINK_PATTERN, (_, title, alias) => {
    const cleanTitle = title.trim()
    const resolved = titleSet.has(normalizeTitle(cleanTitle))
    return `<a class="wiki-link${resolved ? '' : ' unresolved'}" data-note-title="${escapeHtml(cleanTitle)}">${escapeHtml((alias || cleanTitle).trim())}</a>`
  })

  return DOMPurify.sanitize(marked.parse(withWikiLinks, { breaks: true, gfm: true }), {
    ADD_ATTR: ['data-note-title', 'class'],
  })
}

export function makeSnippet(content = '', term = '', maxLength = 110) {
  const plain = content
    .replace(WIKI_LINK_PATTERN, '$1')
    .replace(/[#>*`_\[\]-]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  const index = term ? plain.toLocaleLowerCase().indexOf(term.toLocaleLowerCase()) : -1
  const start = Math.max(0, index > -1 ? index - 30 : 0)
  const snippet = plain.slice(start, start + maxLength)
  return `${start > 0 ? '…' : ''}${snippet}${start + maxLength < plain.length ? '…' : ''}`
}

export function formatRelativeTime(timestamp) {
  const delta = Date.now() - timestamp
  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour

  if (delta < minute) return '刚刚'
  if (delta < hour) return `${Math.floor(delta / minute)} 分钟前`
  if (delta < day) return `${Math.floor(delta / hour)} 小时前`
  if (delta < 7 * day) return `${Math.floor(delta / day)} 天前`
  return new Intl.DateTimeFormat('zh-CN', { month: 'short', day: 'numeric' }).format(timestamp)
}

export function countWords(content = '') {
  const chinese = content.match(/[\u3400-\u9fff]/g)?.length || 0
  const words = content.match(/[a-zA-Z0-9]+/g)?.length || 0
  return chinese + words
}
