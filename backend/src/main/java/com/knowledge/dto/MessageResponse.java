package com.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class MessageResponse {

    private Long id;
    
    private Long sessionId;
    
    private String role;
    
    private String content;
    
    private List<SourceInfo> sources;
    
    private List<String> thinking;
    
    private LocalDateTime createdAt;

    @Data
    public static class SourceInfo {
        private Long docId;
        private String docName;
        private String content;
    }
}
