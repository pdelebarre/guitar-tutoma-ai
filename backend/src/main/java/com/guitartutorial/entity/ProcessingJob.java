package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** One run of a background job (subtitle generation or metadata extraction) for a tutorial. */
@Entity
@Table(name = "processing_job")
public class ProcessingJob {

    public static final int MAX_ERROR_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String tutorialId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobStatus status;

    @Column(length = MAX_ERROR_LENGTH)
    private String errorMessage;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    protected ProcessingJob() {
    }

    public ProcessingJob(String tutorialId, JobType type) {
        this.tutorialId = tutorialId;
        this.type = type;
        this.status = JobStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public void markRunning() {
        status = JobStatus.RUNNING;
        attempts++;
        startedAt = LocalDateTime.now();
        finishedAt = null;
        errorMessage = null;
    }

    public void markSucceeded() {
        status = JobStatus.SUCCEEDED;
        finishedAt = LocalDateTime.now();
    }

    public void markFailed(String message) {
        status = JobStatus.FAILED;
        finishedAt = LocalDateTime.now();
        if (message != null && message.length() > MAX_ERROR_LENGTH) {
            message = message.substring(0, MAX_ERROR_LENGTH);
        }
        errorMessage = message;
    }

    /** Put a job that was running when the application stopped back in the queue. */
    public void requeue() {
        status = JobStatus.PENDING;
        startedAt = null;
    }

    public Long getId() { return id; }
    public String getTutorialId() { return tutorialId; }
    public JobType getType() { return type; }
    public JobStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public int getAttempts() { return attempts; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
}
