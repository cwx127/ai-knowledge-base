package com.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.knowledge.entity.Chunk;
import com.knowledge.entity.Document;
import com.knowledge.mapper.ChunkMapper;
import com.knowledge.mapper.DocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import java.io.File;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChunkService {

    private final ChunkMapper chunkMapper;
    private final DocumentMapper documentMapper;
    private final VectorService vectorService;

    private final int CHUNK_SIZE = 500; // 每个片段的字符数
    private final int OVERLAP = 50; // 片段重叠字符数

    @Async
    public void processDocument(Document document) {
        try {
            // 读取文件内容
            String content = readFileContent(document);

            // 切分文档
            List<String> chunks = splitText(content);

            // 保存片段并生成向量
            for (int i = 0; i < chunks.size(); i++) {
                Chunk chunk = new Chunk();
                chunk.setDocId(document.getId());
                chunk.setContent(chunks.get(i));
                chunk.setSeqNo(i);
                chunkMapper.insert(chunk);

                // 生成向量并存储到 Qdrant
                String vectorId = vectorService.storeVector(chunk);
                chunk.setVectorId(vectorId);
                chunkMapper.updateById(chunk);
            }

            // 更新文档状态
            document.setChunkCount(chunks.size());
            document.setStatus(1); // 已完成
            documentMapper.updateById(document);

        } catch (Exception e) {
            document.setStatus(2); // 失败
            documentMapper.updateById(document);
        }
    }

    public List<Chunk> getChunksByDocId(Long docId) {
        return chunkMapper.selectList(
                new LambdaQueryWrapper<Chunk>()
                        .eq(Chunk::getDocId, docId)
                        .orderByAsc(Chunk::getSeqNo)
        );
    }

    private String readFileContent(Document document) throws IOException {
        String filePath = document.getFilePath();
        String fileType = document.getFileType();

        if ("txt".equals(fileType) || "md".equals(fileType)) {
            return Files.readString(Paths.get(filePath));
        } else if ("pdf".equals(fileType)) {
            // 使用 Apache PDFBox 提取 PDF 文本
            try (PDDocument pdDocument = Loader.loadPDF(new File(filePath))) {
                PDFTextStripper stripper = new PDFTextStripper();
                return stripper.getText(pdDocument);
            } catch (Exception e) {
                log.error("PDF parsing failed", e);
                return "PDF 解析失败";
            }
        }

        return "";

    }

    private List<String> splitText(String text) {
        List<String> chunks = new ArrayList<>();
        int start = 0;

        while (start < text.length()) {
            int end = Math.min(start + CHUNK_SIZE, text.length());

            // 尝试在句子结束处分段
            if (end < text.length()) {
                int lastPeriod = text.lastIndexOf('。', end);
                int lastNewline = text.lastIndexOf('\n', end);
                int breakPoint = Math.max(lastPeriod, lastNewline);
                if (breakPoint > start) {
                    end = breakPoint + 1;
                }
            }

            chunks.add(text.substring(start, end).trim());
            start = end - OVERLAP;
            if (start < 0) start = 0;
        }

        return chunks;
    }
}