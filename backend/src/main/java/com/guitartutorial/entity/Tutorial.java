package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * A tutorial: one directory in the tutorials folder holding a video and, optionally,
 * a tablature PDF and an SRT subtitle file. The directory is the source of the files;
 * this row is the catalogue entry, kept in sync by {@code TutorialCatalogService}.
 */
@Entity
@Table(name = "tutorial")
public class Tutorial {

    @Id
    private String id;

    @Column(nullable = false)
    private String displayName;

    private String videoFilename;
    private String pdfFilename;
    private String subtitleFilename;

    /** True when the directory exists on disk and contains a video. */
    @Column(nullable = false)
    private boolean available;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProcessingStatus subtitleStatus = ProcessingStatus.NONE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProcessingStatus metadataStatus = ProcessingStatus.NONE;

    private Long createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    protected Tutorial() {
    }

    public Tutorial(String id, String displayName, Long createdBy) {
        this.id = id;
        this.displayName = displayName;
        this.createdBy = createdBy;
        this.createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getVideoFilename() { return videoFilename; }
    public void setVideoFilename(String videoFilename) { this.videoFilename = videoFilename; }
    public String getPdfFilename() { return pdfFilename; }
    public void setPdfFilename(String pdfFilename) { this.pdfFilename = pdfFilename; }
    public String getSubtitleFilename() { return subtitleFilename; }
    public void setSubtitleFilename(String subtitleFilename) { this.subtitleFilename = subtitleFilename; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
    public ProcessingStatus getSubtitleStatus() { return subtitleStatus; }
    public void setSubtitleStatus(ProcessingStatus subtitleStatus) { this.subtitleStatus = subtitleStatus; }
    public ProcessingStatus getMetadataStatus() { return metadataStatus; }
    public void setMetadataStatus(ProcessingStatus metadataStatus) { this.metadataStatus = metadataStatus; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public void setStatus(JobType type, ProcessingStatus status) {
        if (type == JobType.SUBTITLES) {
            this.subtitleStatus = status;
        } else {
            this.metadataStatus = status;
        }
    }

    public ProcessingStatus getStatus(JobType type) {
        return type == JobType.SUBTITLES ? subtitleStatus : metadataStatus;
    }
}
