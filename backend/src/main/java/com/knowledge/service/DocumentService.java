package com.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.knowledge.dto.DocumentResponse;
import com.knowledge.entity.Document;
import com.knowledge.mapper.DocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentMapper documentMapper;
    private final ChunkService chunkService;

    private final String uploadDir = "uploads";

    public Document uploadDocument(MultipartFile file) throws IOException {
        // 创建上传目录
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        // 保存文件
        String filename = file.getOriginalFilename();
        String fileType = getFileType(filename);
        Path filePath = uploadPath.resolve(System.currentTimeMillis() + "_" + filename);
        Files.copy(file.getInputStream(), filePath);

        // 创建文档记录
        Document document = new Document();
        document.setFilename(filename);
        document.setFilePath(filePath.toString());
        document.setFileType(fileType);
        document.setChunkCount(0);
        document.setStatus(0); // 处理中
        documentMapper.insert(document);

        // 异步处理文档切分
        chunkService.processDocument(document);

        return document;
    }

    public List<DocumentResponse> listDocuments() {
        List<Document> documents = documentMapper.selectList(
                new LambdaQueryWrapper<Document>().orderByDesc(Document::getCreatedAt)
        );
        return documents.stream().map(this::toResponse).collect(Collectors.toList());
    }

    public Document getDocument(Long id) {
        return documentMapper.selectById(id);
    }

    public void deleteDocument(Long id) {
        Document document = documentMapper.selectById(id);
        if (document != null) {
            // 删除文件
            try {
                Files.deleteIfExists(Paths.get(document.getFilePath()));
            } catch (IOException e) {
                // 忽略删除失败
            }
            // 删除数据库记录
            documentMapper.deleteById(id);
        }
    }

    private String getFileType(String filename) {
        if (filename == null) return "unknown";
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex > 0) {
            return filename.substring(dotIndex + 1).toLowerCase();
        }
        return "unknown";
    }

    private DocumentResponse toResponse(Document document) {
        DocumentResponse response = new DocumentResponse();
        response.setId(document.getId());
        response.setFilename(document.getFilename());
        response.setFileType(document.getFileType());
        response.setChunkCount(document.getChunkCount());
        response.setStatus(document.getStatus());
        response.setCreatedAt(document.getCreatedAt());
        return response;
    }
}