package com.guitartutorial.service;

import com.guitartutorial.dto.JobDto;
import com.guitartutorial.dto.TutorialUploadResponse;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.Tutorial;
import com.guitartutorial.exception.ValidationException;
import com.guitartutorial.storage.TutorialStorage;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The single upload flow: store the files, update the catalogue, then queue the
 * follow-up work (subtitles for a new video, metadata extraction for a new PDF).
 */
@Service
public class TutorialUploadService {

    private final TutorialCatalogService catalog;
    private final TutorialStorage storage;
    private final JobService jobService;

    public TutorialUploadService(TutorialCatalogService catalog, TutorialStorage storage, JobService jobService) {
        this.catalog = catalog;
        this.storage = storage;
        this.jobService = jobService;
    }

    public Tutorial create(String tutorialId, String displayName, Long userId) {
        return catalog.create(tutorialId, displayName, userId);
    }

    public TutorialUploadResponse createWithFiles(String tutorialId, String displayName,
                                                  MultipartFile video, MultipartFile pdf, Long userId) {
        if (isEmpty(video)) {
            throw new ValidationException("A video file is required");
        }
        validateFileTypes(video, pdf);
        catalog.create(tutorialId, displayName, userId);
        return upload(tutorialId, video, pdf);
    }

    public TutorialUploadResponse upload(String tutorialId, MultipartFile video, MultipartFile pdf) {
        if (isEmpty(video) && isEmpty(pdf)) {
            throw new ValidationException("At least one file (video or PDF) must be provided");
        }
        catalog.requireExisting(tutorialId);
        validateFileTypes(video, pdf);

        Path videoPath = isEmpty(video) ? null : storage.storeVideo(tutorialId, video);
        Path pdfPath = isEmpty(pdf) ? null : storage.storePdf(tutorialId, pdf);
        Tutorial tutorial = catalog.refresh(tutorialId);

        List<JobDto> jobs = new ArrayList<>();
        if (videoPath != null) {
            jobs.add(JobDto.from(jobService.enqueue(tutorialId, JobType.SUBTITLES)));
        }
        if (pdfPath != null) {
            jobs.add(JobDto.from(jobService.enqueue(tutorialId, JobType.METADATA)));
        }

        return new TutorialUploadResponse(
                tutorialId,
                tutorial.getDisplayName(),
                videoPath != null,
                pdfPath != null,
                videoPath != null ? videoPath.getFileName().toString() : null,
                pdfPath != null ? pdfPath.getFileName().toString() : null,
                "Files uploaded successfully",
                jobs);
    }

    /** Checks both files before storing either, so a bad PDF doesn't leave a half-done upload. */
    private void validateFileTypes(MultipartFile video, MultipartFile pdf) {
        if (!isEmpty(video) && !storage.isVideo(video.getOriginalFilename())) {
            throw new ValidationException("Invalid video file. Supported formats: "
                    + String.join(", ", storage.videoExtensions().stream().sorted().toList()));
        }
        if (!isEmpty(pdf) && !TutorialStorage.isPdf(pdf.getOriginalFilename())) {
            throw new ValidationException("Invalid PDF file. Only .pdf files are accepted");
        }
    }

    private static boolean isEmpty(MultipartFile file) {
        return file == null || file.isEmpty();
    }
}
