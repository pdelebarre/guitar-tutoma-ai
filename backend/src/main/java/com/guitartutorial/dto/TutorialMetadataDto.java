package com.guitartutorial.dto;

import java.time.LocalDateTime;

public record TutorialMetadataDto(
        String tutorialId,
        String title,
        String tuning,
        String musicalKey,
        String difficulty,
        String techniques,
        String genre,
        LocalDateTime extractedAt
) {}
