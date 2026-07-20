import { describe, expect, it } from 'vitest'
import {
  buildKnowledgeGraph,
  extractTags,
  extractWikiLinks,
  findBacklinks,
  recommendRelatedNotes,
} from './knowledge'

const notes = [
  {
    id: 'a',
    title: '机器学习',
    content: '连接 [[神经网络|深度学习]]，并查看 [[尚未创建]]。 #AI #学习',
    tags: ['AI', '学习'],
  },
  {
    id: 'b',
    title: '神经网络',
    content: '这是机器学习中的模型。回到 [[机器学习]]。 #AI',
    tags: ['AI'],
  },
  {
    id: 'c',
    title: '旅行清单',
    content: '准备衣物与证件。 #生活',
    tags: ['生活'],
  },
]

describe('knowledge helpers', () => {
  it('extracts unique wiki links and aliases', () => {
    expect(extractWikiLinks(notes[0].content)).toEqual([
      { title: '神经网络', alias: '深度学习' },
      { title: '尚未创建', alias: '尚未创建' },
    ])
  })

  it('extracts inline tags without treating headings as tags', () => {
    expect(extractTags('# 标题\n正文 #AI #学习')).toEqual(['AI', '学习'])
  })

  it('builds resolved edges and reports unresolved targets', () => {
    const graph = buildKnowledgeGraph(notes)
    expect(graph.edges).toHaveLength(2)
    expect(graph.unresolved).toEqual([
      { sourceId: 'a', sourceTitle: '机器学习', targetTitle: '尚未创建' },
    ])
  })

  it('finds backlinks', () => {
    expect(findBacklinks(notes, notes[0]).map((note) => note.id)).toEqual(['b'])
  })

  it('ranks linked and semantically related notes first', () => {
    expect(recommendRelatedNotes(notes, notes[0])[0].note.id).toBe('b')
  })
})
