package com.knowledge.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class ToolRegistry {
    
    private final Map<String, ToolExecutor> tools = new HashMap<>();
    
    public void registerTool(String name, ToolExecutor executor) {
        tools.put(name, executor);
    }
    
    public ToolExecutor getTool(String name) {
        return tools.get(name);
    }
    
    public boolean hasTool(String name) {
        return tools.containsKey(name);
    }
    
    public List<ToolDefinition> getToolDefinitions() {
        List<ToolDefinition> definitions = new ArrayList<>();
        
        definitions.add(ToolDefinition.builder()
                .name("search_documents")
                .description("搜索知识库中的文档内容")
                .parameters(List.of(
                        ToolDefinition.ToolParameter.builder()
                                .name("query")
                                .type("string")
                                .description("搜索查询词")
                                .required(true)
                                .build()
                ))
                .build());
        
        definitions.add(ToolDefinition.builder()
                .name("get_current_date")
                .description("获取当前日期和时间")
                .parameters(new ArrayList<>())
                .build());
        
        return definitions;
    }
    
    public interface ToolExecutor {
        String execute(Map<String, String> parameters);
    }
}