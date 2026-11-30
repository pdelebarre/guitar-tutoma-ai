package com.guitartutorial.service;

import com.guitartutorial.dto.PreferenceDto;
import com.guitartutorial.entity.TutorialPreference;
import com.guitartutorial.repository.TutorialPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Each user's own difficulty rating and favourite flag per tutorial. */
@Service
public class PreferenceService {

    static final String DEFAULT_DIFFICULTY = "Beginner";

    private final TutorialPreferenceRepository repository;
    private final TutorialCatalogService catalog;

    public PreferenceService(TutorialPreferenceRepository repository, TutorialCatalogService catalog) {
        this.repository = repository;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public PreferenceDto get(String tutorialId, Long userId) {
        catalog.require(tutorialId);
        return repository.findByUserIdAndTutorialId(userId, tutorialId)
                .map(PreferenceService::toDto)
                .orElse(new PreferenceDto(tutorialId, DEFAULT_DIFFICULTY, false));
    }

    @Transactional(readOnly = true)
    public List<PreferenceDto> listForUser(Long userId) {
        return repository.findByUserId(userId).stream().map(PreferenceService::toDto).toList();
    }

    @Transactional
    public PreferenceDto upsert(String tutorialId, PreferenceDto dto, Long userId) {
        catalog.require(tutorialId);
        TutorialPreference preference = repository.findByUserIdAndTutorialId(userId, tutorialId)
                .orElseGet(() -> new TutorialPreference(userId, tutorialId));
        preference.setDifficultyLevel(dto.difficultyLevel());
        preference.setFavorite(dto.favorite());
        preference.setUpdatedAt(LocalDateTime.now());
        return toDto(repository.save(preference));
    }

    private static PreferenceDto toDto(TutorialPreference p) {
        return new PreferenceDto(p.getTutorialId(), p.getDifficultyLevel(), p.isFavorite());
    }
}
