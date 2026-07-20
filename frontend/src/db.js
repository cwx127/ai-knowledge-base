import Dexie from 'dexie'

export const db = new Dexie('notegraph')

db.version(1).stores({
  notes: '&id,title,folder,*tags,pinned,createdAt,updatedAt',
})

const demoNotes = [
  {
    id: 'welcome-notegraph',
    title: '欢迎来到 NoteGraph',
    folder: '开始使用',
    tags: ['指南', '本地优先'],
    pinned: true,
    createdAt: 1767225600000,
    updatedAt: 1767225600000,
    content: `# 欢迎来到 NoteGraph

这是一个存储在浏览器本地数据库中的个人知识库。你的笔记不会自动上传到服务器。

## 从这里开始

- 打开 [[双向链接与反向链接]]，了解知识如何连接
- 打开 [[知识图谱]]，查看关系网络
- 阅读 [[本地优先与数据备份]]，定期导出数据

你可以直接修改这篇笔记，输入 \`[[笔记标题]]\` 创建链接，并用 \`#标签\` 组织内容。

#指南 #本地优先`,
  },
  {
    id: 'wiki-links',
    title: '双向链接与反向链接',
    folder: '开始使用',
    tags: ['双向链接', '方法'],
    pinned: false,
    createdAt: 1767312000000,
    updatedAt: 1767312000000,
    content: `# 双向链接与反向链接

双向链接让笔记不再只是文件夹里的孤立文档。

## 基本写法

输入 \`[[知识图谱]]\` 就能链接到另一篇笔记。右侧的“反向链接”会显示哪些笔记提到了当前内容。

## 一个小练习

在 [[学习项目路线图]] 中记录项目进展，再链接回 [[欢迎来到 NoteGraph]]。

#双向链接 #方法`,
  },
  {
    id: 'knowledge-graph',
    title: '知识图谱',
    folder: '核心概念',
    tags: ['可视化', '图谱'],
    pinned: true,
    createdAt: 1767398400000,
    updatedAt: 1767398400000,
    content: `# 知识图谱

图谱中的节点代表笔记，连线代表 \`[[双向链接与反向链接|Wiki Link]]\`。

它适合发现三类问题：

1. 没有连接的孤立笔记
2. 被频繁引用的核心主题
3. 尚未创建的链接目标

NoteGraph 会在本地计算这些关系，不需要联网。

#可视化 #图谱`,
  },
  {
    id: 'local-first-backup',
    title: '本地优先与数据备份',
    folder: '核心概念',
    tags: ['本地优先', '备份'],
    pinned: false,
    createdAt: 1767484800000,
    updatedAt: 1767484800000,
    content: `# 本地优先与数据备份

笔记保存在浏览器的 IndexedDB 中，刷新页面或重启电脑后仍然存在。

## 需要记住

- 清理浏览器站点数据会删除本地笔记
- 点击顶部的“导出”可生成 JSON 备份
- JSON 备份可以在另一台电脑导入

下一步可以把数据同步到文件系统，再扩展桌面端。

关联阅读：[[欢迎来到 NoteGraph]]、[[产品迭代清单]]。

#本地优先 #备份`,
  },
  {
    id: 'learning-roadmap',
    title: '学习项目路线图',
    folder: '我的项目',
    tags: ['项目', '学习'],
    pinned: false,
    createdAt: 1767571200000,
    updatedAt: 1767571200000,
    content: `# 学习项目路线图

## 第一阶段

- 跑通笔记 CRUD
- 理解 IndexedDB 数据模型
- 实现 [[双向链接与反向链接]]

## 第二阶段

- 完成 [[知识图谱]]
- 增加本地相关笔记推荐
- 写好 README 与项目复盘

## 第三阶段

- 参考 [[产品迭代清单]] 接入可选 AI 能力

#项目 #学习`,
  },
  {
    id: 'product-backlog',
    title: '产品迭代清单',
    folder: '我的项目',
    tags: ['产品', '规划'],
    pinned: false,
    createdAt: 1767657600000,
    updatedAt: 1767657600000,
    content: `# 产品迭代清单

## 已完成

- [x] Markdown 编辑与预览
- [x] 本地数据库
- [x] 双向链接和知识图谱

## 下一步

- [ ] 文件夹批量导入
- [ ] 可选的本地向量检索
- [ ] 桌面端文件系统同步
- [ ] 基于引用来源的 AI 问答

设计原则来自 [[本地优先与数据备份]]。

#产品 #规划`,
  },
]

export async function ensureSeedData() {
  if (await db.notes.count()) return
  await db.notes.bulkAdd(demoNotes)
}

export async function listNotes() {
  return db.notes.orderBy('updatedAt').reverse().toArray()
}

export async function saveNote(note) {
  await db.notes.put(note)
}

export async function saveNotes(notes) {
  await db.notes.bulkPut(notes)
}

export async function removeNote(id) {
  await db.notes.delete(id)
}

export async function clearNotes() {
  await db.notes.clear()
}

export function createEmptyNote(title = '未命名笔记', folder = '未分类') {
  const now = Date.now()
  return {
    id: crypto.randomUUID(),
    title,
    folder,
    tags: [],
    pinned: false,
    content: `# ${title}\n\n开始记录你的想法...`,
    createdAt: now,
    updatedAt: now,
  }
}
