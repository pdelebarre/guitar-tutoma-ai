package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "playlist_tutorial")
public class PlaylistTutorial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "playlist_id", nullable = false)
    private Playlist playlist;

    @Column(nullable = false)
    private String tutorialId;

    @Column(nullable = false)
    private int ordinalPosition;

    protected PlaylistTutorial() {
    }

    public PlaylistTutorial(Playlist playlist, String tutorialId, int ordinalPosition) {
        this.playlist = playlist;
        this.tutorialId = tutorialId;
        this.ordinalPosition = ordinalPosition;
    }

    public Long getId() { return id; }
    public Playlist getPlaylist() { return playlist; }
    public String getTutorialId() { return tutorialId; }
    public int getOrdinalPosition() { return ordinalPosition; }
    public void setOrdinalPosition(int ordinalPosition) { this.ordinalPosition = ordinalPosition; }
}
