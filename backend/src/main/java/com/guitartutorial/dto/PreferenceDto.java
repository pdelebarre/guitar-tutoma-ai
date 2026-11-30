package com.guitartutorial.dto;

import jakarta.validation.constraints.Size;

public record PreferenceDto(
        String tutorialId,
        @Size(max = 50) String difficultyLevel,
        boolean favorite
) {}
