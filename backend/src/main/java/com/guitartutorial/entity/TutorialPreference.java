package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A user's own difficulty rating and favourite flag for one tutorial. */
@Entity
@Table(name = "tutorial_preference")
public class TutorialPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String tutorialId;

    @Column(length = 50)
    private String difficultyLevel;

    @Column(nullable = false)
    private boolean favorite;

    private LocalDateTime updatedAt;

    protected TutorialPreference() {
    }

    public TutorialPreference(Long userId, String tutorialId) {
        this.userId = userId;
        this.tutorialId = tutorialId;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTutorialId() { return tutorialId; }
    public String getDifficultyLevel() { return difficultyLevel; }
    public void setDifficultyLevel(String difficultyLevel) { this.difficultyLevel = difficultyLevel; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
