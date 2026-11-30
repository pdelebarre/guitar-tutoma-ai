package com.guitartutorial.service;

import com.guitartutorial.dto.PlaylistDto;
import com.guitartutorial.dto.PlaylistTutorialDto;
import com.guitartutorial.entity.Playlist;
import com.guitartutorial.entity.PlaylistTutorial;
import com.guitartutorial.entity.Tutorial;
import com.guitartutorial.exception.ConflictException;
import com.guitartutorial.exception.ResourceNotFoundException;
import com.guitartutorial.repository.PlaylistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Each user's ordered tutorial collections. Other users' playlists are invisible (404). */
@Service
public class PlaylistService {

    private final PlaylistRepository playlistRepository;
    private final TutorialCatalogService catalog;

    public PlaylistService(PlaylistRepository playlistRepository, TutorialCatalogService catalog) {
        this.playlistRepository = playlistRepository;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<PlaylistDto> list(Long userId) {
        List<Playlist> playlists = playlistRepository.findByUserIdOrderByCreatedAtAscIdAsc(userId);
        Map<String, Tutorial> tutorials = catalog.findAll(playlists.stream()
                .flatMap(p -> p.getTutorials().stream().map(PlaylistTutorial::getTutorialId))
                .distinct().toList());
        return playlists.stream().map(p -> toDto(p, tutorials)).toList();
    }

    @Transactional(readOnly = true)
    public PlaylistDto get(Long id, Long userId) {
        return toDto(findOwned(id, userId));
    }

    @Transactional
    public PlaylistDto create(String name, Long userId) {
        return toDto(playlistRepository.save(new Playlist(userId, name.trim())));
    }

    @Transactional
    public PlaylistDto rename(Long id, String name, Long userId) {
        Playlist playlist = findOwned(id, userId);
        playlist.setName(name.trim());
        return toDto(playlist);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        playlistRepository.delete(findOwned(id, userId));
    }

    @Transactional
    public PlaylistDto addTutorial(Long id, String tutorialId, Long userId) {
        Playlist playlist = findOwned(id, userId);
        catalog.require(tutorialId);
        if (playlist.contains(tutorialId)) {
            throw new ConflictException("Tutorial is already in this playlist");
        }
        playlist.add(tutorialId);
        return toDto(playlistRepository.saveAndFlush(playlist));
    }

    @Transactional
    public PlaylistDto reorder(Long id, List<String> tutorialIds, Long userId) {
        Playlist playlist = findOwned(id, userId);
        playlist.reorder(tutorialIds);
        return toDto(playlist);
    }

    @Transactional
    public PlaylistDto removeTutorial(Long id, String tutorialId, Long userId) {
        Playlist playlist = findOwned(id, userId);
        if (!playlist.remove(tutorialId)) {
            throw new ResourceNotFoundException("Tutorial " + tutorialId + " is not in this playlist");
        }
        return toDto(playlist);
    }

    private Playlist findOwned(Long id, Long userId) {
        return playlistRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Playlist not found"));
    }

    private PlaylistDto toDto(Playlist playlist) {
        return toDto(playlist, catalog.findAll(tutorialIds(playlist)));
    }

    private static Collection<String> tutorialIds(Playlist playlist) {
        return playlist.getTutorials().stream().map(PlaylistTutorial::getTutorialId).toList();
    }

    private static PlaylistDto toDto(Playlist playlist, Map<String, Tutorial> tutorials) {
        List<PlaylistTutorialDto> items = playlist.getTutorials().stream()
                .map(pt -> {
                    Tutorial t = tutorials.get(pt.getTutorialId());
                    return new PlaylistTutorialDto(pt.getTutorialId(),
                            t != null ? t.getDisplayName() : pt.getTutorialId(), pt.getOrdinalPosition());
                })
                .toList();
        return new PlaylistDto(playlist.getId(), playlist.getName(), playlist.getCreatedAt(), items);
    }
}
