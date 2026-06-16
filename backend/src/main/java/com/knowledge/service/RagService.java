package com.knowledge.service;

import com.knowledge.dto.MessageResponse.SourceInfo;
import com.knowledge.entity.Document;
import com.knowledge.entity.Chunk;
import com.knowledge.mapper.DocumentMapper;
import com.knowledge.mapper.ChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RagService {

    private final VectorService vectorService;
    private final DocumentMapper documentMapper;
    private final ChunkMapper chunkMapper;
    private final WebClient webClient;

    @Value("${ai.service.url}")
    private String aiServiceUrl;

    private final int TOP_K = 5;

    public List<SourceInfo> retrieve(Long sessionId, String question) {
        List<SourceInfo> sources = new ArrayList<>();

        try {
            String rewrittenQuery = rewriteQuery(question);
            List<Map<String, Object>> results = vectorService.searchSimilar(rewrittenQuery, TOP_K);

            for (Map<String, Object> result : results) {
                double score = (Double) result.get("score");
                if (score < 0.5) continue;

                Map<String, Object> payload = (Map<String, Object>) result.get("payload");
                Long docId = ((Number) payload.get("doc_id")).longValue();
                Long chunkId = ((Number) payload.get("chunk_id")).longValue();
                String content = (String) payload.get("content");

                Document document = documentMapper.selectById(docId);
                String docName = document != null ? document.getFilename() : "未知文档";

                SourceInfo source = new SourceInfo();
                source.setDocId(docId);
                source.setDocName(docName);
                source.setContent(content);
                sources.add(source);
            }

        } catch (Exception e) {
            log.error("Retrieve failed", e);
        }

        return sources;
    }

    private String rewriteQuery(String question) {
        return question;
    }

    public String buildPrompt(List<SourceInfo> sources, String question) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个智能助手，擅长基于提供的知识文档回答问题。\n");
        prompt.append("请根据以下参考文档回答用户的问题：\n\n");

        for (int i = 0; i < sources.size(); i++) {
            SourceInfo source = sources.get(i);
            prompt.append("【参考文档").append(i + 1).append("】\n");
            prompt.append("文档名称：").append(source.getDocName()).append("\n");
            prompt.append("内容片段：").append(source.getContent()).append("\n\n");
        }

        prompt.append("用户问题：").append(question).append("\n\n");
        prompt.append("请基于以上参考文档，用简洁明了的语言回答用户的问题。");

        return prompt.toString();
    }

    // ========== 新增方法 ==========

    /**
     * 调用 LLM 生成回答
     */
    public String callLLM(String prompt) {
        try {
            Map<String, Object> request = new HashMap<>();
            request.put("prompt", prompt);
            request.put("max_tokens", 2000);
            request.put("temperature", 0.7);

            Map<String, Object> response = webClient.post()
                    .uri(aiServiceUrl + "/chat")
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            return (String) response.get("response");
        } catch (Exception e) {
            log.error("LLM call failed", e);
            return "抱歉，AI服务暂时不可用。";
        }
    }

    /**
     * 搜索相似片段（返回简化格式）
     */
    public List<Map<String, Object>> searchSimilarChunks(String query, int topK) {
        List<Map<String, Object>> results = new ArrayList<>();

        try {
            List<Map<String, Object>> vectorResults = vectorService.searchSimilar(query, topK);

            for (Map<String, Object> result : vectorResults) {
                Map<String, Object> payload = (Map<String, Object>) result.get("payload");
                Long docId = ((Number) payload.get("doc_id")).longValue();

                Document document = documentMapper.selectById(docId);
                String docName = document != null ? document.getFilename() : "未知文档";

                Map<String, Object> chunkResult = new HashMap<>();
                chunkResult.put("docName", docName);
                chunkResult.put("content", payload.get("content"));
                results.add(chunkResult);
            }
        } catch (Exception e) {
            log.error("Search similar chunks failed", e);
        }

        return results;
    }

    /**
     * 构建最终回答
     */
    public String buildAnswer(List<SourceInfo> sources, String question, String context) {
        String prompt = buildPrompt(sources, question);
        if (!context.isEmpty()) {
            prompt = "对话历史：\n" + context + "\n\n" + prompt;
        }
        return callLLM(prompt);
    }
}