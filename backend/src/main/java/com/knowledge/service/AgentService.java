package com.knowledge.service;

import com.knowledge.dto.MessageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {
    
    private final RagService ragService;
    private final ReActService reActService;
    
    public MessageResponse runAgent(Long sessionId, String question) {
        MessageResponse response = new MessageResponse();
        response.setRole("assistant");
        response.setSources(new ArrayList<>());
        response.setThinking(new ArrayList<>());
        
        log.info("Agent received question: {}", question);
        
        try {
            ReActService.Result result = reActService.executeReAct(question, sessionId);
            
            response.setContent(result.answer());
            response.setThinking(result.thoughts());
            response.setSources(result.sources());
            
        } catch (Exception e) {
            log.error("Agent execution failed", e);
            response.setContent("抱歉，处理您的问题时出现了错误。");
            response.getThinking().add("错误：" + e.getMessage());
        }
        
        return response;
    }
}