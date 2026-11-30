package com.guitartutorial.dto;

import java.time.LocalDateTime;

/**
 * @param userId     author, or null for comments written before accounts existed
 * @param authorName author's display name, or null
 * @param editable   true when the current user wrote this comment
 */
public record CommentDto(
        Long id,
        String tutorialId,
        String text,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long userId,
        String authorName,
        boolean editable
) {}
