package com.guitartutorial.service;

import com.guitartutorial.dto.SearchResultDto;
import com.guitartutorial.entity.TutorialMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** HTTP client for the search service ({@code scripts/chroma_service.py}). */
@Service
public class ChromaServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ChromaServiceClient.class);

    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public ChromaServiceClient(@Value("${chroma.service.url:http://localhost:8001}") String baseUrl,
                               ObjectMapper objectMapper) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    /** Replaces the indexed chunks of a tutorial. Throws if the service is unreachable or fails. */
    public void indexTutorial(String tutorialId, String[] chunks, TutorialMetadata metadata) {
        if (chunks == null || chunks.length == 0) {
            log.warn("No text chunks to index for tutorial '{}'", tutorialId);
            return;
        }
        Map<String, String> meta = new HashMap<>();
        meta.put("title", nullToEmpty(metadata.getTitle()));
        meta.put("difficulty", nullToEmpty(metadata.getDifficulty()));
        meta.put("genre", nullToEmpty(metadata.getGenre()));
        meta.put("techniques", nullToEmpty(metadata.getTechniques()));
        meta.put("tuning", nullToEmpty(metadata.getTuning()));
        meta.put("musicalKey", nullToEmpty(metadata.getMusicalKey()));

        post("/index", Map.of("tutorialId", tutorialId, "chunks", List.of(chunks), "metadata", meta),
                Duration.ofSeconds(120));
        log.info("Indexed {} chunks for tutorial '{}'", chunks.length, tutorialId);
    }

    /** Semantic search; one result per tutorial, best first. Returns an empty list if the service is down. */
    public List<SearchResultDto> search(String query, int nResults) {
        JsonNode response;
        try {
            response = post("/search", Map.of("query", query, "nResults", nResults), Duration.ofSeconds(30));
        } catch (RuntimeException e) {
            log.warn("Search failed: {}", e.getMessage());
            return List.of();
        }
        JsonNode results = response.get("results");
        if (results == null || !results.isArray()) {
            return List.of();
        }

        Map<String, JsonNode> first = new LinkedHashMap<>();
        Map<String, Double> bestScore = new HashMap<>();
        Map<String, List<String>> chunks = new HashMap<>();
        for (JsonNode r : results) {
            String tid = text(r, "tutorialId");
            if (tid.isEmpty()) {
                continue;
            }
            first.putIfAbsent(tid, r);
            double score = r.has("relevanceScore") ? r.get("relevanceScore").asDouble() : 0.0;
            bestScore.merge(tid, score, Math::max);
            String chunk = text(r, "chunk");
            if (!chunk.isEmpty()) {
                chunks.computeIfAbsent(tid, k -> new ArrayList<>()).add(chunk);
            }
        }

        return first.entrySet().stream()
                .map(e -> {
                    JsonNode r = e.getValue();
                    return new SearchResultDto(e.getKey(), text(r, "title"), null,
                            text(r, "tuning"), text(r, "musicalKey"), text(r, "difficulty"),
                            text(r, "techniques"), text(r, "genre"), false, false,
                            bestScore.get(e.getKey()), chunks.getOrDefault(e.getKey(), List.of()));
                })
                .sorted(Comparator.comparingDouble(SearchResultDto::relevanceScore).reversed())
                .toList();
    }

    public boolean isHealthy() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/health"))
                    .timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200
                    && "ok".equals(objectMapper.readTree(response.body()).path("status").asText());
        } catch (Exception e) {
            return false;
        } 
    }

    private JsonNode post(String path, Object body, Duration timeout) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .header("Content-Type", "application/json")
                    .timeout(timeout)
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Search service returned " + response.statusCode() + " for " + path);
            }
            return objectMapper.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling the search service", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Search service unreachable: " + e.getMessage(), e);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
