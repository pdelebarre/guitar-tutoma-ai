package com.guitartutorial.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "playlist")
public class Playlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "playlist", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordinalPosition ASC")
    private List<PlaylistTutorial> tutorials = new ArrayList<>();

    protected Playlist() {
    }

    public Playlist(Long userId, String name) {
        this.userId = userId;
        this.name = name;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<PlaylistTutorial> getTutorials() { return tutorials; }

    public boolean contains(String tutorialId) {
        return tutorials.stream().anyMatch(pt -> pt.getTutorialId().equals(tutorialId));
    }

    public void add(String tutorialId) {
        tutorials.add(new PlaylistTutorial(this, tutorialId, tutorials.size()));
    }

    public boolean remove(String tutorialId) {
        boolean removed = tutorials.removeIf(pt -> pt.getTutorialId().equals(tutorialId));
        renumber();
        return removed;
    }

    /**
     * Apply a new order. Tutorials listed first, in the given order; any tutorial
     * not mentioned keeps its relative order after them.
     */
    public void reorder(List<String> tutorialIds) {
        List<PlaylistTutorial> ordered = new ArrayList<>();
        for (String id : tutorialIds) {
            tutorials.stream()
                    .filter(pt -> pt.getTutorialId().equals(id) && !ordered.contains(pt))
                    .findFirst()
                    .ifPresent(ordered::add);
        }
        tutorials.stream().filter(pt -> !ordered.contains(pt)).forEach(ordered::add);
        tutorials.clear();
        tutorials.addAll(ordered);
        renumber();
    }

    private void renumber() {
        for (int i = 0; i < tutorials.size(); i++) {
            tutorials.get(i).setOrdinalPosition(i);
        }
    }
}
