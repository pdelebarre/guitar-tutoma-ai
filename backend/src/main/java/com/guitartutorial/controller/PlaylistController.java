package com.guitartutorial.controller;

import com.guitartutorial.dto.AddTutorialRequest;
import com.guitartutorial.dto.CreatePlaylistRequest;
import com.guitartutorial.dto.PlaylistDto;
import com.guitartutorial.dto.ReorderRequest;
import com.guitartutorial.security.CurrentUserId;
import com.guitartutorial.service.PlaylistService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The signed-in user's playlists. */
@RestController
@RequestMapping("/api/playlists")
public class PlaylistController {

    private final PlaylistService playlistService;

    public PlaylistController(PlaylistService playlistService) {
        this.playlistService = playlistService;
    }

    @GetMapping
    public List<PlaylistDto> list(@CurrentUserId Long userId) {
        return playlistService.list(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlaylistDto create(@Valid @RequestBody CreatePlaylistRequest request, @CurrentUserId Long userId) {
        return playlistService.create(request.name(), userId);
    }

    @GetMapping("/{id}")
    public PlaylistDto get(@PathVariable Long id, @CurrentUserId Long userId) {
        return playlistService.get(id, userId);
    }

    @PutMapping("/{id}")
    public PlaylistDto rename(@PathVariable Long id, @Valid @RequestBody CreatePlaylistRequest request,
                              @CurrentUserId Long userId) {
        return playlistService.rename(id, request.name(), userId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @CurrentUserId Long userId) {
        playlistService.delete(id, userId);
    }

    @PostMapping("/{id}/tutorials")
    @ResponseStatus(HttpStatus.CREATED)
    public PlaylistDto addTutorial(@PathVariable Long id, @Valid @RequestBody AddTutorialRequest request,
                                   @CurrentUserId Long userId) {
        return playlistService.addTutorial(id, request.tutorialId(), userId);
    }

    @PutMapping("/{id}/tutorials")
    public PlaylistDto reorder(@PathVariable Long id, @Valid @RequestBody ReorderRequest request,
                               @CurrentUserId Long userId) {
        return playlistService.reorder(id, request.tutorialIds(), userId);
    }

    @DeleteMapping("/{id}/tutorials/{tutorialId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTutorial(@PathVariable Long id, @PathVariable String tutorialId,
                               @CurrentUserId Long userId) {
        playlistService.removeTutorial(id, tutorialId, userId);
    }
}
