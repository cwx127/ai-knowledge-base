package com.knowledge.service;

import com.knowledge.dto.MessageResponse.SourceInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReActService {
    
    private final RagService ragService;
    private final ToolRegistry toolRegistry;
    
    private static final int MAX_ITERATIONS = 3;
    
    public Result executeReAct(String question, Long sessionId) {
        List<String> thoughts = new ArrayList<>();
        List<SourceInfo> sources = new ArrayList<>();
        String currentContext = "";
        
        initializeTools();
        
        for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
            log.info("ReAct iteration {}", iteration + 1);
            
            String prompt = buildPrompt(question, currentContext, thoughts);
            String response = ragService.callLLM(prompt);
            log.info("LLM response: {}", response);
            
            ToolCall toolCall = parseToolCall(response);
            
            if (toolCall != null) {
                thoughts.add("思考 " + (iteration + 1) + ": 调用工具 " + toolCall.name);
                String toolResult = executeTool(toolCall.name, toolCall.parameters);
                currentContext += "\n工具结果: " + toolResult;
                
                if ("search_documents".equals(toolCall.name)) {
                    sources = ragService.retrieve(sessionId, question);
                }
            } else {
                thoughts.add("思考 " + (iteration + 1) + ": 直接回答");
                return new Result(extractFinalAnswer(response), thoughts, sources);
            }
        }
        
        String finalAnswer = ragService.buildAnswer(sources, question, currentContext);
        thoughts.add("思考 " + MAX_ITERATIONS + ": 总结回答");
        return new Result(finalAnswer, thoughts, sources);
    }
    
    private void initializeTools() {
        toolRegistry.registerTool("search_documents", params -> {
            String query = params.get("query");
            StringBuilder sb = new StringBuilder();
            List<Map<String, Object>> results = ragService.searchSimilarChunks(query, 5);
            for (Map<String, Object> result : results) {
                sb.append("文档: ").append(result.get("docName")).append("\n");
                sb.append("内容: ").append(result.get("content")).append("\n");
            }
            return sb.toString();
        });
        
        toolRegistry.registerTool("get_current_date", params -> {
            LocalDateTime now = LocalDateTime.now();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return "当前时间: " + now.format(formatter);
        });
    }
    
    private String buildPrompt(String question, String context, List<String> thoughts) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是AI助手，请按格式思考和行动：\n\n");
        sb.append("思考: 分析问题决定是否调用工具\n");
        sb.append("行动: 需要调用工具时使用格式：工具名(参数名=值)\n");
        sb.append("回答: 直接回答问题\n\n");
        
        sb.append("可用工具:\n");
        for (ToolDefinition tool : toolRegistry.getToolDefinitions()) {
            sb.append("- ").append(tool.getName()).append(": ").append(tool.getDescription()).append("\n");
        }
        sb.append("\n");
        
        if (!context.isEmpty()) {
            sb.append("上下文:\n").append(context).append("\n\n");
        }
        
        sb.append("用户问题: ").append(question).append("\n");
        return sb.toString();
    }
    
    private ToolCall parseToolCall(String response) {
        if (response.contains("search_documents")) {
            return new ToolCall("search_documents", Map.of("query", ""));
        }
        if (response.contains("get_current_date")) {
            return new ToolCall("get_current_date", Map.of());
        }
        return null;
    }
    
    private String executeTool(String toolName, Map<String, String> parameters) {
        ToolRegistry.ToolExecutor executor = toolRegistry.getTool(toolName);
        return executor != null ? executor.execute(parameters) : "未知工具";
    }
    
    private String extractFinalAnswer(String response) {
        return response.replaceAll("思考:\\s*", "").replaceAll("行动:\\s*", "").trim();
    }
    
    private record ToolCall(String name, Map<String, String> parameters) {}
    
    public record Result(String answer, List<String> thoughts, List<SourceInfo> sources) {}
}