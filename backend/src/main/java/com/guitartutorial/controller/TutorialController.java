package com.guitartutorial.controller;

import com.guitartutorial.dto.JobDto;
import com.guitartutorial.dto.TutorialInfo;
import com.guitartutorial.dto.TutorialMetadataDto;
import com.guitartutorial.dto.TutorialUploadResponse;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.Tutorial;
import com.guitartutorial.exception.ResourceNotFoundException;
import com.guitartutorial.exception.TutorialNotFoundException;
import com.guitartutorial.exception.ValidationException;
import com.guitartutorial.security.CurrentUserId;
import com.guitartutorial.service.JobService;
import com.guitartutorial.service.MetadataExtractionService;
import com.guitartutorial.service.TutorialCatalogService;
import com.guitartutorial.service.TutorialUploadService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The tutorial catalogue, uploads, extracted metadata and background jobs. */
@RestController
@RequestMapping("/api/tutorials")
public class TutorialController {

    private final TutorialCatalogService catalog;
    private final TutorialUploadService uploadService;
    private final MetadataExtractionService metadataService;
    private final JobService jobService;

    public TutorialController(TutorialCatalogService catalog, TutorialUploadService uploadService,
                              MetadataExtractionService metadataService, JobService jobService) {
        this.catalog = catalog;
        this.uploadService = uploadService;
        this.metadataService = metadataService;
        this.jobService = jobService;
    }

    @GetMapping
    public List<TutorialInfo> list() {
        return catalog.list();
    }

    @GetMapping("/{id}")
    public TutorialInfo get(@PathVariable String id) {
        return catalog.find(id).orElseThrow(() -> new TutorialNotFoundException(id));
    }

    /** Creates a tutorial and uploads its files in one request. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TutorialUploadResponse> createWithFiles(
            @CurrentUserId Long userId,
            @RequestParam("tutorialId") String tutorialId,
            @RequestParam(value = "displayName", required = false) String displayName,
            @RequestPart(value = "video", required = false) MultipartFile video,
            @RequestPart(value = "pdf", required = false) MultipartFile pdf) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(uploadService.createWithFiles(tutorialId, displayName, video, pdf, userId));
    }

    /** Creates an empty tutorial; files follow with {@code upload-files}. Kept for the iOS app. */
    @PostMapping("/create")
    public Map<String, String> create(
            @CurrentUserId Long userId,
            @RequestParam("tutorialId") String tutorialId,
            @RequestParam(value = "displayName", required = false) String displayName) {
        Tutorial tutorial = uploadService.create(tutorialId, displayName, userId);
        return Map.of(
                "tutorialId", tutorial.getId(),
                "displayName", tutorial.getDisplayName(),
                "message", "Tutorial created successfully");
    }

    /** Adds or replaces the video and/or PDF of an existing tutorial. */
    @PostMapping(value = "/{id}/upload-files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TutorialUploadResponse uploadFiles(
            @CurrentUserId Long userId,
            @PathVariable String id,
            @RequestPart(value = "video", required = false) MultipartFile video,
            @RequestPart(value = "pdf", required = false) MultipartFile pdf) {
        return uploadService.upload(id, video, pdf);
    }

    @GetMapping("/{id}/metadata")
    public TutorialMetadataDto metadata(@PathVariable String id) {
        catalog.require(id);
        return metadataService.getMetadata(id)
                .orElseThrow(() -> new ResourceNotFoundException("No metadata found for tutorial: " + id));
    }

    @GetMapping("/{id}/jobs")
    public List<JobDto> jobs(@PathVariable String id) {
        catalog.require(id);
        return jobService.history(id);
    }

    /** Re-runs subtitle generation ({@code subtitles}) or metadata extraction ({@code metadata}). */
    @PostMapping("/{id}/jobs/{type}")
    public ResponseEntity<JobDto> retry(@CurrentUserId Long userId, @PathVariable String id,
                                        @PathVariable String type) {
        Tutorial tutorial = catalog.require(id);
        JobType jobType = parseJobType(type);
        if (jobType == JobType.METADATA && tutorial.getPdfFilename() == null) {
            throw new ValidationException("This tutorial has no PDF to extract metadata from");
        }
        return ResponseEntity.accepted().body(JobDto.from(jobService.enqueue(id, jobType)));
    }

    private static JobType parseJobType(String type) {
        try {
            return JobType.valueOf(type.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Unknown job type: " + type + " (expected 'subtitles' or 'metadata')");
        }
    }
}
