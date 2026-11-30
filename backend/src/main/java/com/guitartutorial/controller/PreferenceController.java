package com.guitartutorial.controller;

import com.guitartutorial.dto.PreferenceDto;
import com.guitartutorial.dto.UserPreferenceDto;
import com.guitartutorial.security.CurrentUserId;
import com.guitartutorial.service.PreferenceService;
import com.guitartutorial.service.UserPreferenceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The signed-in user's per-tutorial preferences and application settings. */
@RestController
public class PreferenceController {

    private final PreferenceService preferenceService;
    private final UserPreferenceService userPreferenceService;

    public PreferenceController(PreferenceService preferenceService, UserPreferenceService userPreferenceService) {
        this.preferenceService = preferenceService;
        this.userPreferenceService = userPreferenceService;
    }

    /** All of the user's tutorial preferences in one call (for the library view). */
    @GetMapping("/api/preferences")
    public List<PreferenceDto> listTutorialPreferences(@CurrentUserId Long userId) {
        return preferenceService.listForUser(userId);
    }

    @GetMapping("/api/tutorials/{tutorialId}/preferences")
    public PreferenceDto getTutorialPreference(@PathVariable String tutorialId, @CurrentUserId Long userId) {
        return preferenceService.get(tutorialId, userId);
    }

    @PutMapping("/api/tutorials/{tutorialId}/preferences")
    public PreferenceDto updateTutorialPreference(@PathVariable String tutorialId,
                                                  @Valid @RequestBody PreferenceDto dto,
                                                  @CurrentUserId Long userId) {
        return preferenceService.upsert(tutorialId, dto, userId);
    }

    @GetMapping("/api/user/preferences")
    public UserPreferenceDto getUserPreferences(@CurrentUserId Long userId) {
        return userPreferenceService.get(userId);
    }

    @PutMapping("/api/user/preferences")
    public UserPreferenceDto updateUserPreferences(@Valid @RequestBody UserPreferenceDto dto,
                                                   @CurrentUserId Long userId) {
        return userPreferenceService.upsert(userId, dto);
    }
}
