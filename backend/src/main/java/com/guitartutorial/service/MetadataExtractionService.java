package com.guitartutorial.service;

import com.guitartutorial.dto.TutorialMetadataDto;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.TutorialMetadata;
import com.guitartutorial.repository.TutorialMetadataRepository;
import com.guitartutorial.storage.TutorialStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Extracts song metadata from a tutorial's PDF:
 * PDF text (PDFBox) → LLM via Ollama ({@code extract_metadata.py}) → database → ChromaDB index.
 * Runs as a background job; re-running it updates the existing record.
 */
@Service
public class MetadataExtractionService implements JobHandler {

    private static final Logger log = LoggerFactory.getLogger(MetadataExtractionService.class);
    private static final int CHUNK_SIZE = 1000;

    private final TutorialStorage storage;
    private final PdfProcessingService pdfProcessingService;
    private final TutorialMetadataRepository metadataRepository;
    private final ChromaServiceClient chromaServiceClient;
    private final ProcessRunner processRunner;
    private final ObjectMapper objectMapper;
    private final Path scriptsDirectory;
    private final String ollamaUrl;
    private final String ollamaModel;
    private final Duration timeout;

    public MetadataExtractionService(
            TutorialStorage storage,
            PdfProcessingService pdfProcessingService,
            TutorialMetadataRepository metadataRepository,
            ChromaServiceClient chromaServiceClient,
            ProcessRunner processRunner,
            ObjectMapper objectMapper,
            @Value("${scripts.directory:scripts}") String scriptsDirectory,
            @Value("${ollama.url:http://localhost:11434}") String ollamaUrl,
            @Value("${ollama.model:llama3.2:3b}") String ollamaModel,
            @Value("${ollama.timeout-seconds:600}") long timeoutSeconds) {
        this.storage = storage;
        this.pdfProcessingService = pdfProcessingService;
        this.metadataRepository = metadataRepository;
        this.chromaServiceClient = chromaServiceClient;
        this.processRunner = processRunner;
        this.objectMapper = objectMapper;
        this.scriptsDirectory = Paths.get(scriptsDirectory).toAbsolutePath().normalize();
        this.ollamaUrl = ollamaUrl;
        this.ollamaModel = ollamaModel;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    @Override
    public JobType type() {
        return JobType.METADATA;
    }

    @Override
    public void run(String tutorialId) throws Exception {
        Path pdf = storage.findPdf(tutorialId)
                .orElseThrow(() -> new IllegalStateException("Tutorial has no PDF file"));
        String text = pdfProcessingService.extractText(pdf);
        if (text.isBlank()) {
            throw new IllegalStateException("The PDF contains no extractable text");
        }

        JsonNode extracted = callLlm(text);

        TutorialMetadata metadata = metadataRepository.findByTutorialId(tutorialId)
                .orElseGet(() -> new TutorialMetadata(tutorialId));
        metadata.update(
                textOrNull(extracted, "title"),
                textOrNull(extracted, "tuning"),
                textOrNull(extracted, "musicalKey"),
                textOrNull(extracted, "difficulty"),
                textOrNull(extracted, "techniques"),
                textOrNull(extracted, "genre"),
                textOrNull(extracted, "_rawLlmResponse"));
        metadata = metadataRepository.save(metadata);
        log.info("Metadata saved for tutorial '{}': title={}, difficulty={}",
                tutorialId, metadata.getTitle(), metadata.getDifficulty());

        // Search indexing is best effort: the metadata itself is already stored.
        try {
            chromaServiceClient.indexTutorial(tutorialId, pdfProcessingService.chunkText(text, CHUNK_SIZE), metadata);
            metadata.setIndexedInChroma(true);
            metadataRepository.save(metadata);
        } catch (RuntimeException e) {
            log.warn("Search indexing failed for tutorial '{}': {}", tutorialId, e.getMessage());
        }
    }

    public Optional<TutorialMetadataDto> getMetadata(String tutorialId) {
        return metadataRepository.findByTutorialId(tutorialId).map(MetadataExtractionService::toDto);
    }

    private JsonNode callLlm(String text) throws Exception {
        Path script = scriptsDirectory.resolve("extract_metadata.py");
        if (!Files.isRegularFile(script)) {
            throw new IllegalStateException("Metadata script not found: " + script);
        }
        Path workDir = Files.createTempDirectory("metadata-");
        try {
            Path textFile = workDir.resolve("text.txt");
            Path jsonFile = workDir.resolve("metadata.json");
            Files.writeString(textFile, text, StandardCharsets.UTF_8);
            processRunner.run(List.of(
                    "python3", script.toString(),
                    textFile.toString(), jsonFile.toString(),
                    "--ollama-url", ollamaUrl,
                    "--model", ollamaModel), timeout, "extract_metadata");
            if (!Files.isRegularFile(jsonFile)) {
                throw new IllegalStateException("Metadata extraction produced no output");
            }
            return objectMapper.readTree(Files.readString(jsonFile, StandardCharsets.UTF_8));
        } finally {
            try {
                FileSystemUtils.deleteRecursively(workDir);
            } catch (IOException e) {
                log.debug("Could not delete {}", workDir);
            }
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.isTextual() ? value.asText() : value.toString();
        return text.isBlank() || "null".equalsIgnoreCase(text) ? null : text.trim();
    }

    static TutorialMetadataDto toDto(TutorialMetadata m) {
        return new TutorialMetadataDto(m.getTutorialId(), m.getTitle(), m.getTuning(), m.getMusicalKey(),
                m.getDifficulty(), m.getTechniques(), m.getGenre(), m.getExtractedAt());
    }
}
