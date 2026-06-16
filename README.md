# 智问云 · AI Agent 个人知识库

基于 **RAG（检索增强生成）+ ReAct Agent** 架构的智能文档问答平台。上传文档后，AI 能够基于文档内容进行多轮对话问答，并通过 ReAct 代理自主决策调用工具来回答复杂问题。

## 核心功能

- **文档管理** — 支持上传 Markdown、TXT、PDF 文件，自动分块、向量化并存入向量数据库
- **RAG 智能问答** — 基于文档内容进行语义检索，将相关片段作为上下文交由大模型生成精准回答
- **ReAct Agent 推理** — AI 自主决策是否调用搜索工具或日期工具，最多 3 轮推理循环，思考过程可视化
- **多轮对话** — 完整的会话管理，支持创建、切换、删除会话，历史消息持久化存储

## 技术架构

```
┌─────────────────────────────────────────────────┐
│                    Frontend                      │
│              Vue 3 + Element Plus                │
│                  (Vite 构建)                      │
└─────────────────────┬───────────────────────────┘
                      │ HTTP / API
┌─────────────────────▼───────────────────────────┐
│                    Backend                       │
│            Spring Boot 3.2 (Java 17)             │
│  ┌──────────┬──────────┬──────────────────────┐ │
│  │ Document │  Agent   │  RAG / ReAct Service │ │
│  │ Service  │ Service  │  (检索 + 推理循环)    │ │
│  └──────────┴──────────┴──────────────────────┘ │
└──────┬────────────┬──────────────┬──────────────┘
       │            │              │
┌──────▼──┐  ┌──────▼──┐  ┌───────▼──────┐
│  MySQL  │  │  Redis  │  │   Qdrant     │
│ (数据)   │  │ (缓存)   │  │ (向量数据库)  │
└─────────┘  └─────────┘  └──────────────┘
       │
┌──────▼──────────┐
│  AI Service     │
│  Python Flask   │
│  端口 5001       │
│  ┌────────────┐ │
│  │ 智谱 AI API │ │
│  │ GLM-4      │ │
│  │ embedding-2│ │
│  └────────────┘ │
└─────────────────┘
```

| 层级 | 技术栈 | 说明 |
|------|--------|------|
| 前端 | Vue 3 + Element Plus + Vite | 单页面应用，暗色侧边栏 + 聊天界面 |
| 后端 | Spring Boot 3.2 + MyBatis-Plus | RESTful API，异步文档处理 |
| 数据库 | MySQL 8.0 | 文档、会话、消息数据 |
| 缓存 | Redis 6 | 会话缓存 |
| 向量库 | Qdrant | 文档片段向量存储与语义检索 |
| AI 服务 | Python Flask + 智谱 AI | 文本向量化 + LLM 对话 |

## 数据流

```
用户提问 → ChatController → AgentService → ReActService（推理循环）
                                                    ↓
                  用户 ← 答案 + 来源 + 思考过程 ← LLM ← RAG 上下文
                                                    ↑
                          Qdrant 语义检索 ← 向量化 ← 文档分块
```

## 快速开始

### 环境要求

- Docker & Docker Compose
- Java 17+ & Maven 3.8+
- Python 3.8+
- Node.js 18+
- 智谱 AI API Key（[申请地址](https://open.bigmodel.cn/)）

### 1. 启动基础设施

```bash
docker-compose up -d
```

启动后：
- MySQL → `localhost:3307`（root / root）
- Redis → `localhost:16379`
- Qdrant → `localhost:16333`（HTTP）/ `localhost:16334`（gRPC）

### 2. 初始化数据库

连接 MySQL 执行 `backend/src/main/resources/db/init.sql`，或手动导入：

```bash
mysql -h localhost -P 3307 -u root -proot < backend/src/main/resources/db/init.sql
```

### 3. 启动 AI 服务

```bash
cd ai-service
cp .env.example .env
# 编辑 .env，填入你的智谱 AI API Key
pip install -r requirements.txt
python app.py
# → 运行在 http://localhost:5001
```

### 4. 启动后端

```bash
cd backend
mvn clean package -DskipTests
mvn spring-boot:run
# → 运行在 http://localhost:8080
```

### 5. 启动前端

```bash
cd frontend
npm install
npm run dev
# → 运行在 http://localhost:5173
```

### 6. 访问应用

打开浏览器访问 `http://localhost:5173`，上传文档后即可开始问答。

## 项目结构

```
ai-knowledge-base/
├── docker-compose.yml         # MySQL + Redis + Qdrant 容器编排
├── ai-service/                # Python AI 微服务
│   ├── app.py                 # Flask 路由：/embed、/chat、/health
│   └── requirements.txt       # Python 依赖
├── backend/                   # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── resources/
│       │   ├── application.yml  # 数据源、AI 服务、Qdrant 配置
│       │   └── db/init.sql      # 数据库建表脚本
│       └── java/com/knowledge/
│           ├── controller/      # REST 接口
│           ├── service/         # 核心业务逻辑
│           │   ├── RagService     # RAG 检索增强生成
│           │   ├── ReActService   # ReAct 代理推理循环
│           │   ├── AgentService   # 代理调度
│           │   ├── VectorService  # 向量存储与检索
│           │   └── ChunkService   # 文档分块处理
│           ├── entity/          # 数据库实体
│           ├── mapper/          # MyBatis-Plus Mapper
│           └── config/          # 配置类
└── frontend/                  # Vue 3 前端
    └── src/
        ├── App.vue            # 主界面（聊天 + 侧边栏 + 文档管理）
        └── main.js            # 应用入口
```

## API 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/documents/upload` | 上传文档（multipart/form-data） |
| GET | `/api/documents` | 获取文档列表 |
| DELETE | `/api/documents/{id}` | 删除文档 |
| POST | `/api/chat/session` | 创建新会话 |
| GET | `/api/chat/sessions` | 获取会话列表 |
| DELETE | `/api/chat/session/{id}` | 删除会话 |
| POST | `/api/chat/message` | 发送消息并获取 AI 回复 |
| GET | `/api/chat/messages/{sessionId}` | 获取会话消息历史 |
| POST | `/api/agent/query` | 直接调用 Agent（无会话） |

## 待优化项

- [ ] ReAct 工具调用从字符串匹配升级为结构化 JSON 解析
- [ ] Query Rewriting（查询重写）目前为透传桩代码
- [ ] 接入 Swagger/OpenAPI 文档
- [ ] 添加用户认证与权限控制
- [ ] 支持更多文件格式（Word、Excel 等）
- [ ] 前端路由拆分，不再单文件 SPA

## License

MIT
