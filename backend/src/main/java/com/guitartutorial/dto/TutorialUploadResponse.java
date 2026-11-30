package com.guitartutorial.dto;

import java.util.List;

public record TutorialUploadResponse(
        String tutorialId,
        String displayName,
        boolean videoUploaded,
        boolean pdfUploaded,
        String videoFilename,
        String pdfFilename,
        String message,
        List<JobDto> jobs
) {}
