package com.knowledge.controller;

import com.knowledge.dto.MessageResponse;
import com.knowledge.dto.ResponseDTO;
import com.knowledge.service.AgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @PostMapping("/query")
    public ResponseDTO<MessageResponse> query(@RequestBody Map<String, Object> request) {
        Long sessionId = request.get("sessionId") != null ?
                ((Number) request.get("sessionId")).longValue() : null;
        String question = (String) request.get("question");

        MessageResponse response = agentService.runAgent(sessionId, question);
        return ResponseDTO.success(response);
    }
}