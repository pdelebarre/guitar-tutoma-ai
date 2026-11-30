package com.guitartutorial.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record UserPreferenceDto(
        Long userId,
        @Pattern(regexp = "light|dark", message = "Theme must be 'light' or 'dark'") String theme,
        @Size(max = 20) String defaultDifficultyFilter,
        @Pattern(regexp = "asc|desc", message = "Sort direction must be 'asc' or 'desc'") String defaultSortDirection,
        @Min(1) @Max(200) Integer itemsPerPage,
        LocalDateTime updatedAt
) {}
