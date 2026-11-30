package com.guitartutorial.exception;

import com.guitartutorial.entity.ProcessingStatus;
import org.springframework.http.HttpStatus;

/**
 * No subtitle file yet. Returns 404 while generation is queued or running (clients poll),
 * and 409 once generation has failed (clients stop polling; a retry must be requested).
 */
public class SubtitlesUnavailableException extends ApiException {

    public SubtitlesUnavailableException(String tutorialId, ProcessingStatus status) {
        super(status == ProcessingStatus.FAILED ? HttpStatus.CONFLICT : HttpStatus.NOT_FOUND,
                status == ProcessingStatus.FAILED
                        ? "Subtitle generation failed for tutorial: " + tutorialId
                        : "Subtitles are not ready yet for tutorial: " + tutorialId);
        with("tutorialId", tutorialId);
        with("subtitleStatus", status);
    }
}
