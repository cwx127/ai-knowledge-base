package com.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.knowledge.dto.MessageResponse;
import com.knowledge.entity.ChatMessage;
import com.knowledge.entity.ChatSession;
import com.knowledge.mapper.ChatMessageMapper;
import com.knowledge.mapper.ChatSessionMapper;
import com.knowledge.dto.MessageResponse.SourceInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final RagService ragService;
    private final AgentService agentService;

    public ChatSession createSession() {
        ChatSession session = new ChatSession();
        session.setTitle("新建会话");
        session.setStatus(1);
        sessionMapper.insert(session);
        return session;
    }

    public ChatSession getSession(Long sessionId) {
        return sessionMapper.selectById(sessionId);
    }

    public List<ChatSession> listSessions() {
        return sessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .orderByDesc(ChatSession::getUpdatedAt)
        );
    }

    public void deleteSession(Long sessionId) {
        sessionMapper.deleteById(sessionId);
    }

    public MessageResponse sendMessage(Long sessionId, String question) {
        // 如果没有会话ID，创建新会话
        if (sessionId == null) {
            ChatSession session = createSession();
            sessionId = session.getId();
        }

        // 保存用户消息
        ChatMessage userMessage = new ChatMessage();
        userMessage.setSessionId(sessionId);
        userMessage.setRole("user");
        userMessage.setContent(question);
        messageMapper.insert(userMessage);

        // 使用 Agent 进行推理
        MessageResponse response = agentService.runAgent(sessionId, question);

        // 保存 AI 回答
        ChatMessage assistantMessage = new ChatMessage();
        assistantMessage.setSessionId(sessionId);
        assistantMessage.setRole("assistant");
        assistantMessage.setContent(response.getContent());

        // 序列化来源信息
        if (response.getSources() != null && !response.getSources().isEmpty()) {
            StringBuilder sourcesJson = new StringBuilder("[");
            for (SourceInfo source : response.getSources()) {
                sourcesJson.append("{\"docId\":").append(source.getDocId())
                        .append(",\"docName\":\"").append(source.getDocName()).append("\"")
                        .append(",\"content\":\"").append(source.getContent().replace("\"", "\\\"")).append("\"},");
            }
            sourcesJson.deleteCharAt(sourcesJson.length() - 1);
            sourcesJson.append("]");
            assistantMessage.setSources(sourcesJson.toString());
        }

        // 序列化思考过程
        if (response.getThinking() != null && !response.getThinking().isEmpty()) {
            StringBuilder thinkingJson = new StringBuilder("[");
            for (String thought : response.getThinking()) {
                thinkingJson.append("\"").append(thought.replace("\"", "\\\"")).append("\",");
            }
            thinkingJson.deleteCharAt(thinkingJson.length() - 1);
            thinkingJson.append("]");
            assistantMessage.setThinking(thinkingJson.toString());
        }

        messageMapper.insert(assistantMessage);

        // 更新会话标题（第一条消息时）
        ChatSession session = sessionMapper.selectById(sessionId);
        if ("新建会话".equals(session.getTitle())) {
            session.setTitle(question.length() > 20 ? question.substring(0, 20) + "..." : question);
            session.setUpdatedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        }

        // 返回响应
        response.setId(assistantMessage.getId());
        response.setSessionId(sessionId);
        response.setCreatedAt(assistantMessage.getCreatedAt());
        return response;
    }

    public List<MessageResponse> getMessages(Long sessionId) {
        List<ChatMessage> messages = messageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByAsc(ChatMessage::getCreatedAt)
        );

        return messages.stream().map(this::toResponse).collect(Collectors.toList());
    }

    private MessageResponse toResponse(ChatMessage message) {
        MessageResponse response = new MessageResponse();
        response.setId(message.getId());
        response.setSessionId(message.getSessionId());
        response.setRole(message.getRole());
        response.setContent(message.getContent());
        response.setCreatedAt(message.getCreatedAt());

        // 解析来源信息（简化处理）
        response.setSources(new ArrayList<>());

        // 解析思考过程（简化处理）
        response.setThinking(new ArrayList<>());

        return response;
    }
}