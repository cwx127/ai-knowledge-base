package com.knowledge.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocumentResponse {

    private Long id;

    private String filename;

    private String fileType;

    private Integer chunkCount;

    private Integer status;

    private LocalDateTime createdAt;
}