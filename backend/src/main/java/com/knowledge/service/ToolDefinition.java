package com.knowledge.service;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ToolDefinition {
    
    private String name;
    
    private String description;
    
    private List<ToolParameter> parameters;
    
    @Data
    @Builder
    public static class ToolParameter {
        private String name;
        private String type;
        private String description;
        private boolean required;
    }
}
