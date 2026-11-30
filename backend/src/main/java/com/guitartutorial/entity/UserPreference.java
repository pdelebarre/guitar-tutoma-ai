package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Application-wide settings of one user (theme, default filters). */
@Entity
@Table(name = "user_preference")
public class UserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    @Column(length = 20)
    private String theme;

    @Column(length = 20)
    private String defaultDifficultyFilter;

    @Column(length = 10)
    private String defaultSortDirection;

    private Integer itemsPerPage;

    private LocalDateTime updatedAt;

    protected UserPreference() {
    }

    public UserPreference(Long userId) {
        this.userId = userId;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }
    public String getDefaultDifficultyFilter() { return defaultDifficultyFilter; }
    public void setDefaultDifficultyFilter(String v) { this.defaultDifficultyFilter = v; }
    public String getDefaultSortDirection() { return defaultSortDirection; }
    public void setDefaultSortDirection(String v) { this.defaultSortDirection = v; }
    public Integer getItemsPerPage() { return itemsPerPage; }
    public void setItemsPerPage(Integer itemsPerPage) { this.itemsPerPage = itemsPerPage; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
