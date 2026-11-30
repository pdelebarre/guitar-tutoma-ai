package com.guitartutorial.dto;

import com.guitartutorial.entity.ProcessingStatus;

/**
 * A tutorial as listed in the library.
 *
 * @param hasSubtitle    true when subtitles exist or can still be generated (i.e. not FAILED)
 * @param subtitleStatus exact state of the subtitle file / generation
 * @param metadataStatus state of the song-metadata extraction from the PDF
 */
public record TutorialInfo(
        String id,
        String name,
        String videoFilename,
        boolean hasSubtitle,
        boolean hasTablature,
        ProcessingStatus subtitleStatus,
        ProcessingStatus metadataStatus
) {}
