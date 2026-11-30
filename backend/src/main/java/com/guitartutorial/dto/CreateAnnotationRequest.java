package com.guitartutorial.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateAnnotationRequest(
        @PositiveOrZero(message = "Invalid annotation position") int pageNumber,
        @PositiveOrZero(message = "Invalid annotation position") double x,
        @PositiveOrZero(message = "Invalid annotation position") double y,
        @PositiveOrZero(message = "Invalid annotation position") double width,
        @PositiveOrZero(message = "Invalid annotation position") double height,
        @NotBlank(message = "Annotation content must not be blank") @Size(max = 10000) String content,
        @NotBlank(message = "Annotation type is required")
        @Pattern(regexp = "text|underline|highlight|drawing", message = "Unknown annotation type")
        String type,
        @Size(max = 1_000_000) String strokeData,
        @Size(max = 50) String color
) {}
