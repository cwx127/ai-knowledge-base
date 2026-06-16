-- 创建数据库（如果不存在）
CREATE DATABASE IF NOT EXISTS knowledge_base
DEFAULT CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

-- 使用这个数据库
USE knowledge_base;

-- ==================== 文档表 ====================
CREATE TABLE IF NOT EXISTS document (
                                        id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '文档ID',
                                        filename VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_path VARCHAR(500) COMMENT '文件存储路径',
    file_type VARCHAR(20) COMMENT '文件类型：md/txt/pdf',
    chunk_count INT DEFAULT 0 COMMENT '切分片段数',
    status TINYINT DEFAULT 1 COMMENT '状态：0-处理中 1-已完成 2-失败',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_status (status)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档表';

-- ==================== 文档片段表 ====================
CREATE TABLE IF NOT EXISTS chunk (
                                     id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '片段ID',
                                     doc_id BIGINT NOT NULL COMMENT '所属文档ID',
                                     content TEXT NOT NULL COMMENT '片段文本内容',
                                     seq_no INT NOT NULL COMMENT '片段序号',
                                     vector_id VARCHAR(64) COMMENT 'Qdrant 中的向量ID',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    FOREIGN KEY (doc_id) REFERENCES document(id) ON DELETE CASCADE,
    INDEX idx_doc_id (doc_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档片段表';

-- ==================== 对话会话表 ====================
CREATE TABLE IF NOT EXISTS chat_session (
                                            id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '会话ID',
                                            title VARCHAR(200) COMMENT '会话标题（首条消息摘要）',
    status TINYINT DEFAULT 1 COMMENT '状态：0-已归档 1-活跃',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对话会话表';

-- ==================== 消息表 ====================
CREATE TABLE IF NOT EXISTS chat_message (
                                            id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',
                                            session_id BIGINT NOT NULL COMMENT '所属会话ID',
                                            role ENUM('user','assistant','system') NOT NULL COMMENT '消息角色',
    content TEXT NOT NULL COMMENT '消息内容',
    sources JSON COMMENT '引用来源 [{doc_id, chunk_id, content}]',
    thinking TEXT COMMENT 'Agent 思考过程（JSON 数组）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    FOREIGN KEY (session_id) REFERENCES chat_session(id) ON DELETE CASCADE,
    INDEX idx_session_id (session_id, created_at)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息表';