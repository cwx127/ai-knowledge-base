package com.knowledge.controller;

import com.knowledge.dto.MessageResponse;
import com.knowledge.dto.ResponseDTO;
import com.knowledge.entity.ChatSession;
import com.knowledge.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/session")
    public ResponseDTO<ChatSession> createSession() {
        ChatSession session = chatService.createSession();
        return ResponseDTO.success(session);
    }

    @GetMapping("/sessions")
    public ResponseDTO<List<ChatSession>> listSessions() {
        List<ChatSession> sessions = chatService.listSessions();
        return ResponseDTO.success(sessions);
    }

    @GetMapping("/messages/{sessionId}")
    public ResponseDTO<List<MessageResponse>> getMessages(@PathVariable Long sessionId) {
        List<MessageResponse> messages = chatService.getMessages(sessionId);
        return ResponseDTO.success(messages);
    }

    @PostMapping("/message")
    public ResponseDTO<MessageResponse> sendMessage(@RequestBody Map<String, Object> request) {
        Long sessionId = request.get("sessionId") != null ?
                ((Number) request.get("sessionId")).longValue() : null;
        String question = (String) request.get("question");

        MessageResponse response = chatService.sendMessage(sessionId, question);
        return ResponseDTO.success(response);
    }

    @DeleteMapping("/session/{sessionId}")
    public ResponseDTO<Void> deleteSession(@PathVariable Long sessionId) {
        chatService.deleteSession(sessionId);
        return ResponseDTO.success();
    }
}