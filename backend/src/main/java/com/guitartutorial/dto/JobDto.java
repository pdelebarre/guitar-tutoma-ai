package com.guitartutorial.dto;

import com.guitartutorial.entity.JobStatus;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.ProcessingJob;

import java.time.LocalDateTime;

public record JobDto(
        Long id,
        String tutorialId,
        JobType type,
        JobStatus status,
        String errorMessage,
        int attempts,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
    public static JobDto from(ProcessingJob job) {
        return new JobDto(job.getId(), job.getTutorialId(), job.getType(), job.getStatus(),
                job.getErrorMessage(), job.getAttempts(), job.getCreatedAt(),
                job.getStartedAt(), job.getFinishedAt());
    }
}
