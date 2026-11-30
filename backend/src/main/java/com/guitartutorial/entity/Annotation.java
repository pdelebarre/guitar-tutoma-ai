package com.guitartutorial.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A user's private mark on one page of a tutorial's tablature PDF. */
@Entity
@Table(name = "annotation")
public class Annotation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String tutorialId;

    private Long userId;

    @Column(nullable = false)
    private int pageNumber;

    @Column(nullable = false)
    private double x;

    @Column(nullable = false)
    private double y;

    @Column(nullable = false)
    private double width;

    @Column(nullable = false)
    private double height;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private String type = "text";

    @Column(columnDefinition = "TEXT")
    private String strokeData;

    private String color;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected Annotation() {
    }

    public Annotation(String tutorialId, Long userId) {
        this.tutorialId = tutorialId;
        this.userId = userId;
        this.createdAt = LocalDateTime.now();
    }

    public void update(int pageNumber, double x, double y, double width, double height,
                       String content, String type, String strokeData, String color) {
        this.pageNumber = pageNumber;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.content = content;
        if (type != null) {
            this.type = type;
        }
        this.strokeData = strokeData;
        this.color = color;
    }

    public Long getId() { return id; }
    public String getTutorialId() { return tutorialId; }
    public Long getUserId() { return userId; }
    public int getPageNumber() { return pageNumber; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public String getContent() { return content; }
    public String getType() { return type; }
    public String getStrokeData() { return strokeData; }
    public String getColor() { return color; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
