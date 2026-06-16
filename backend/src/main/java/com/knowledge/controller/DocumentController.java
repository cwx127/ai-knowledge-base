package com.knowledge.controller;

import com.knowledge.dto.DocumentResponse;
import com.knowledge.dto.ResponseDTO;
import com.knowledge.entity.Document;
import com.knowledge.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping("/upload")
    public ResponseDTO<Document> upload(@RequestParam("file") MultipartFile file) throws IOException {
        Document document = documentService.uploadDocument(file);
        return ResponseDTO.success(document);
    }

    @GetMapping
    public ResponseDTO<List<DocumentResponse>> list() {
        List<DocumentResponse> documents = documentService.listDocuments();
        return ResponseDTO.success(documents);
    }

    @DeleteMapping("/{id}")
    public ResponseDTO<Void> delete(@PathVariable Long id) {
        documentService.deleteDocument(id);
        return ResponseDTO.success();
    }
}