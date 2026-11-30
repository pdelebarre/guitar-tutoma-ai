package com.guitartutorial.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePlaylistRequest(
        @NotBlank(message = "Playlist name must not be blank")
        @Size(max = 255, message = "Playlist name must be at most 255 characters")
        String name
) {}
