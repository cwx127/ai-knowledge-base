package com.knowledge.dto;

import lombok.Data;

@Data
public class DocumentUploadRequest {

    private String filename;

    private String fileType;
}