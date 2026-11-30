package com.guitartutorial.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
        @NotBlank(message = "Comment text must not be blank")
        @Size(max = 10000, message = "Comment must be at most 10000 characters")
        String text
) {}
