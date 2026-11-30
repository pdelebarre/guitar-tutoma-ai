package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Song attributes extracted from a tutorial's PDF by the LLM. At most one per tutorial. */
@Entity
@Table(name = "tutorial_metadata")
public class TutorialMetadata {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String tutorialId;

    private String title;
    private String tuning;
    private String musicalKey;
    private String difficulty;

    @Column(length = 1000)
    private String techniques;

    private String genre;

    @Column(columnDefinition = "TEXT")
    private String rawLlmResponse;

    private LocalDateTime extractedAt;

    @Column(nullable = false)
    private boolean indexedInChroma;

    protected TutorialMetadata() {
    }

    public TutorialMetadata(String tutorialId) {
        this.tutorialId = tutorialId;
    }

    public void update(String title, String tuning, String musicalKey, String difficulty,
                       String techniques, String genre, String rawLlmResponse) {
        this.title = title;
        this.tuning = tuning;
        this.musicalKey = musicalKey;
        this.difficulty = difficulty;
        this.techniques = truncate(techniques, 1000);
        this.genre = genre;
        this.rawLlmResponse = rawLlmResponse;
        this.extractedAt = LocalDateTime.now();
        this.indexedInChroma = false;
    }

    private static String truncate(String value, int max) {
        return value != null && value.length() > max ? value.substring(0, max) : value;
    }

    public Long getId() { return id; }
    public String getTutorialId() { return tutorialId; }
    public String getTitle() { return title; }
    public String getTuning() { return tuning; }
    public String getMusicalKey() { return musicalKey; }
    public String getDifficulty() { return difficulty; }
    public String getTechniques() { return techniques; }
    public String getGenre() { return genre; }
    public String getRawLlmResponse() { return rawLlmResponse; }
    public LocalDateTime getExtractedAt() { return extractedAt; }
    public boolean isIndexedInChroma() { return indexedInChroma; }
    public void setIndexedInChroma(boolean indexedInChroma) { this.indexedInChroma = indexedInChroma; }
}
