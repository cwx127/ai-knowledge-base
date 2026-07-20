# NoteGraph

一个本地优先、可视化的个人知识库。使用 Markdown 记录内容，通过 `[[双向链接]]`、反向链接和知识图谱把零散笔记连接起来。

[![Vue 3](https://img.shields.io/badge/Vue-3.5-42b883)](https://vuejs.org/)
[![IndexedDB](https://img.shields.io/badge/Storage-IndexedDB-176b4d)](https://developer.mozilla.org/docs/Web/API/IndexedDB_API)
[![Tests](https://img.shields.io/badge/tests-5%20passed-2f855a)](#测试与构建)
[![License](https://img.shields.io/badge/license-MIT-bd6038)](LICENSE)

![NoteGraph 工作区](docs/notegraph-workspace.png)

## 为什么做这个项目

很多个人知识库项目一开始就接入大模型、向量数据库和多个后端服务，结果本地启动困难，核心的“记录、连接、查找”体验反而没有跑通。

NoteGraph 先完成一个可独立使用的知识闭环：

1. 笔记保存在浏览器本地数据库，无需账号和云服务。
2. Markdown 与双向链接构成知识网络。
3. 图谱、反向链接和本地推荐帮助发现内容关系。
4. JSON 备份与 Markdown 导入保证数据可迁移。

这个版本不依赖 API Key、Docker、MySQL、Redis 或向量数据库，适合个人学习、作品展示和后续迭代。

## 核心功能

- Markdown 编辑、分栏预览和常用格式工具
- 笔记新增、修改、删除、收藏、文件夹与标签管理
- `[[笔记标题]]` 和 `[[笔记标题|显示文字]]` 双向链接
- 自动计算出链、反向链接和未创建链接
- Three.js 三维力导向知识图谱，支持自动旋转、节点聚焦、全部网络和当前邻域
- 基于链接、共同标签和文本相似度的本地相关推荐
- 标题、正文、文件夹和标签全文搜索
- Markdown/TXT 批量导入，JSON 全量备份，单篇 Markdown 导出
- IndexedDB 自动保存、深浅主题和响应式布局
- `Ctrl + K` 快速命令面板

![NoteGraph 知识图谱](docs/notegraph-graph.png)

## 快速开始

### Windows 一键启动

双击仓库中的 `start-notegraph.bat`。首次运行会自动安装依赖，随后打开浏览器。

桌面上也提供了 `启动 NoteGraph.bat` 入口。

### 命令行启动

环境要求：Node.js 18 或更高版本。

```bash
git clone https://github.com/cwx127/ai-knowledge-base.git
cd ai-knowledge-base
npm install
npm run dev
```

打开 [http://localhost:5173](http://localhost:5173)。首次进入会自动创建 6 篇演示笔记。

### 常用命令

```bash
npm run dev       # 开发模式
npm test          # 运行核心逻辑测试
npm run build     # 生产构建
npm run preview   # 预览生产包
```

## 数据保存在哪里

笔记保存在当前浏览器的 IndexedDB 数据库 `notegraph` 中。刷新页面、关闭浏览器或重启电脑不会丢失数据，但清理浏览器站点数据会删除它。

建议定期点击顶部的“导出”按钮生成 JSON 备份。备份文件可以重新导入，也可以迁移到另一台电脑。

## 技术架构

```mermaid
flowchart LR
    UI[Vue 3 工作区] --> DB[(IndexedDB / Dexie)]
    UI --> MD[Marked + DOMPurify]
    UI --> LINK[双链与反链分析]
    LINK --> GRAPH[Three.js 三维图谱]
    LINK --> REC[本地相关笔记推荐]
    DB --> BACKUP[JSON / Markdown 导入导出]
```

| 层级 | 技术 | 用途 |
| --- | --- | --- |
| UI | Vue 3 + Vite | 单页应用与组件状态 |
| 本地数据库 | IndexedDB + Dexie | 笔记持久化与索引 |
| Markdown | Marked + DOMPurify | 内容渲染与 XSS 防护 |
| 图谱 | 3d-force-graph + Three.js | 三维力导向布局、WebGL 渲染与交互 |
| 图标 | Lucide | 统一的界面图标 |
| 测试 | Vitest | 双链、标签、图谱和推荐逻辑 |

图谱模块采用动态导入，只在用户打开图谱时加载。节点按文件夹分色，并提供方向粒子、当前笔记高亮、收藏与孤立状态、自动旋转、节点聚焦和移动端适配。生产构建已按 Vue、存储、Markdown、图标和图谱拆包，降低首屏负担。

## 数据模型

```js
{
  id: "uuid",
  title: "笔记标题",
  content: "# Markdown 内容",
  folder: "文件夹",
  tags: ["标签"],
  pinned: false,
  createdAt: 1767225600000,
  updatedAt: 1767225600000
}
```

双向链接不额外存储为表，而是从 Markdown 正文实时解析。这样导出的 Markdown 仍然可读，也避免正文和关系数据不一致。

## 项目结构

```text
ai-knowledge-base/
├─ frontend/
│  ├─ src/components/        # 工作区、侧栏、图谱、上下文面板
│  ├─ src/utils/knowledge.js # 双链、反链、推荐与 Markdown 逻辑
│  ├─ src/db.js              # IndexedDB 数据层与演示数据
│  └─ src/App.vue            # 应用状态与完整业务流程
├─ backend/                  # 早期 Spring Boot + RAG 实验代码
├─ ai-service/               # 早期 Python AI 服务实验代码
├─ start-notegraph.bat       # Windows 一键启动
└─ package.json              # 根目录统一命令
```

`backend/`、`ai-service/` 和 `docker-compose.yml` 保留了项目早期的 RAG + Agent 实验，当前 NoteGraph V1.0 不依赖它们。这样既保留学习过程，也让主产品保持低门槛可运行。

## 快捷键

| 快捷键 | 功能 |
| --- | --- |
| `Ctrl + K` | 打开快速命令 |
| `Ctrl + N` | 新建笔记 |
| `Ctrl + S` | 立即保存 |
| `Ctrl + Shift + G` | 打开知识图谱 |
| `Esc` | 关闭命令面板或移动端侧栏 |

## 测试与构建

当前测试覆盖：

- Wiki Link 与别名解析
- 标签提取
- 图谱节点、边和未创建链接
- 反向链接计算
- 本地相关笔记排序

```bash
npm test
npm run build
```

## 后续路线

- 文件系统目录与 Markdown 文件双向同步
- PWA 离线安装和数据恢复提醒
- Web Worker 中的本地全文索引
- 可选的本地 Embedding 与语义检索
- 带引用来源的 AI 问答，而不是无来源聊天
- Tauri 桌面端与插件机制

## License

[MIT](LICENSE)
