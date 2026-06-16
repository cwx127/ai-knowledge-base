package com.knowledge.service;

import com.knowledge.entity.Chunk;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class VectorService {

    @Value("${ai.qdrant.host}")
    private String qdrantHost;

    @Value("${ai.qdrant.port}")
    private int qdrantPort;

    @Value("${ai.qdrant.collection}")
    private String collectionName;

    @Value("${ai.service.url}")
    private String aiServiceUrl;

    private final WebClient webClient;

    public String storeVector(Chunk chunk) {
        // 调用 Python AI 服务获取向量
        Map<String, Object> request = Map.of("text", chunk.getContent());

        Map response = webClient.post()
                .uri(aiServiceUrl + "/embed")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        List<Double> vector = (List<Double>) response.get("vector");

        // 存储到 Qdrant
        String vectorId = String.valueOf(chunk.getId());
        storeInQdrant(vectorId, vector, chunk);

        return vectorId;
    }

    public List<Map<String, Object>> searchSimilar(String query, int topK) {
        // 获取查询向量
        Map<String, Object> request = Map.of("text", query);

        Map response = webClient.post()
                .uri(aiServiceUrl + "/embed")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        List<Double> queryVector = (List<Double>) response.get("vector");

        // 在 Qdrant 中搜索
        return searchInQdrant(queryVector, topK);
    }

    private void storeInQdrant(String id, List<Double> vector, Chunk chunk) {
        // Qdrant 存储逻辑
        Map<String, Object> point = Map.of(
                "id", id,
                "vector", vector,
                "payload", Map.of(
                        "doc_id", chunk.getDocId(),
                        "chunk_id", chunk.getId(),
                        "content", chunk.getContent()
                )
        );

        webClient.post()
                .uri("http://" + qdrantHost + ":" + qdrantPort + "/collections/" + collectionName + "/points")
                .bodyValue(Map.of("points", List.of(point)))
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }

    private List<Map<String, Object>> searchInQdrant(List<Double> vector, int topK) {
        Map<String, Object> request = Map.of(
                "vector", vector,
                "limit", topK,
                "with_payload", true
        );

        Map response = webClient.post()
                .uri("http://" + qdrantHost + ":" + qdrantPort + "/collections/" + collectionName + "/search")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        return (List<Map<String, Object>>) response.get("result");
    }
}