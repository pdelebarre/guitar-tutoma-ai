package com.guitartutorial.dto;

import java.util.List;

/** One tutorial matched by semantic search, with the matching text chunks. */
public record SearchResultDto(
        String tutorialId,
        String title,
        String name,
        String tuning,
        String musicalKey,
        String difficulty,
        String techniques,
        String genre,
        boolean hasSubtitle,
        boolean hasTablature,
        double relevanceScore,
        List<String> matchedChunks
) {
    public SearchResultDto withTutorial(TutorialInfo tutorial) {
        return new SearchResultDto(tutorialId, title, tutorial.name(), tuning, musicalKey, difficulty,
                techniques, genre, tutorial.hasSubtitle(), tutorial.hasTablature(), relevanceScore, matchedChunks);
    }
}
