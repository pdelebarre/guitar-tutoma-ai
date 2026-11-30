package com.guitartutorial.service;

import com.guitartutorial.dto.UserPreferenceDto;
import com.guitartutorial.entity.UserPreference;
import com.guitartutorial.repository.UserPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class UserPreferenceService {

    private final UserPreferenceRepository repository;

    public UserPreferenceService(UserPreferenceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public UserPreferenceDto get(Long userId) {
        return repository.findByUserId(userId)
                .map(UserPreferenceService::toDto)
                .orElseGet(() -> new UserPreferenceDto(userId, "light", "All", "asc", 20, null));
    }

    /** Partial update: only non-null fields are changed. */
    @Transactional
    public UserPreferenceDto upsert(Long userId, UserPreferenceDto dto) {
        UserPreference pref = repository.findByUserId(userId).orElseGet(() -> new UserPreference(userId));
        if (dto.theme() != null) pref.setTheme(dto.theme());
        if (dto.defaultDifficultyFilter() != null) pref.setDefaultDifficultyFilter(dto.defaultDifficultyFilter());
        if (dto.defaultSortDirection() != null) pref.setDefaultSortDirection(dto.defaultSortDirection());
        if (dto.itemsPerPage() != null) pref.setItemsPerPage(dto.itemsPerPage());
        pref.setUpdatedAt(LocalDateTime.now());
        return toDto(repository.save(pref));
    }

    private static UserPreferenceDto toDto(UserPreference p) {
        return new UserPreferenceDto(p.getUserId(), p.getTheme(), p.getDefaultDifficultyFilter(),
                p.getDefaultSortDirection(), p.getItemsPerPage(), p.getUpdatedAt());
    }
}
