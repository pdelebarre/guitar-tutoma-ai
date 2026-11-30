package com.guitartutorial.controller;

import com.guitartutorial.dto.SearchResultDto;
import com.guitartutorial.dto.TutorialInfo;
import com.guitartutorial.exception.ValidationException;
import com.guitartutorial.service.ChromaServiceClient;
import com.guitartutorial.service.TutorialCatalogService;
import com.guitartutorial.entity.Tutorial;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tutorials/search")
public class SearchController {

    private final ChromaServiceClient chromaServiceClient;
    private final TutorialCatalogService catalog;

    public SearchController(ChromaServiceClient chromaServiceClient, TutorialCatalogService catalog) {
        this.chromaServiceClient = chromaServiceClient;
        this.catalog = catalog;
    }

    /** Semantic search over the text of all tutorial PDFs. */
    @GetMapping
    public Map<String, Object> search(@RequestParam("q") String query,
                                      @RequestParam(value = "n", defaultValue = "10") int nResults) {
        if (query.isBlank()) {
            throw new ValidationException("Query parameter 'q' is required");
        }
        if (query.length() > 500) {
            throw new ValidationException("Query is too long");
        }
        List<SearchResultDto> results = chromaServiceClient.search(query, Math.clamp(nResults, 1, 50));
        Map<String, Tutorial> tutorials = catalog.findAll(results.stream().map(SearchResultDto::tutorialId).toList());

        // Only tutorials that still exist; enrich them with the catalogue's name and flags.
        List<SearchResultDto> enriched = results.stream()
                .filter(r -> tutorials.containsKey(r.tutorialId()) && tutorials.get(r.tutorialId()).isAvailable())
                .map(r -> {
                    TutorialInfo info = TutorialCatalogService.toInfo(tutorials.get(r.tutorialId()));
                    return r.withTutorial(info);
                })
                .toList();

        return Map.of("query", query, "results", enriched, "totalResults", enriched.size());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        boolean healthy = chromaServiceClient.isHealthy();
        return Map.of(
                "chromaService", healthy ? "healthy" : "unreachable",
                "status", healthy ? "ok" : "degraded");
    }
}
