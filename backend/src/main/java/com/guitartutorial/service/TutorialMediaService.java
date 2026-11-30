package com.guitartutorial.service;

import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.ProcessingStatus;
import com.guitartutorial.entity.Tutorial;
import com.guitartutorial.exception.ResourceNotFoundException;
import com.guitartutorial.exception.StorageException;
import com.guitartutorial.exception.SubtitlesUnavailableException;
import com.guitartutorial.storage.TutorialStorage;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Serves a tutorial's files: video, tablature PDF and subtitles (as WebVTT). */
@Service
public class TutorialMediaService {

    private final TutorialCatalogService catalog;
    private final TutorialStorage storage;
    private final JobService jobService;

    public TutorialMediaService(TutorialCatalogService catalog, TutorialStorage storage, JobService jobService) {
        this.catalog = catalog;
        this.storage = storage;
        this.jobService = jobService;
    }

    public Resource video(String tutorialId) {
        catalog.require(tutorialId);
        Path video = storage.findVideo(tutorialId)
                .orElseThrow(() -> new ResourceNotFoundException("No video file for this tutorial"));
        return new FileSystemResource(video);
    }

    public Resource tablature(String tutorialId) {
        catalog.require(tutorialId);
        Path pdf = storage.findPdf(tutorialId)
                .orElseThrow(() -> new ResourceNotFoundException("No tablature file for this tutorial"));
        return new FileSystemResource(pdf);
    }

    /**
     * The subtitles as WebVTT. If there are none yet, generation is queued (once) and a
     * {@link SubtitlesUnavailableException} tells the client whether to keep polling.
     */
    public Resource subtitles(String tutorialId) {
        Tutorial tutorial = catalog.require(tutorialId);
        var srt = storage.findSubtitle(tutorialId);
        if (srt.isPresent()) {
            return new ByteArrayResource(srtToVtt(srt.get())) {
                @Override
                public String getFilename() {
                    return tutorialId + ".vtt";
                }
            };
        }
        ProcessingStatus status = tutorial.getSubtitleStatus();
        if (status == ProcessingStatus.NONE || status == ProcessingStatus.READY) {
            jobService.enqueue(tutorialId, JobType.SUBTITLES);
            status = ProcessingStatus.PENDING;
        }
        throw new SubtitlesUnavailableException(tutorialId, status);
    }

    /** SRT and WebVTT differ only by the header and the millisecond separator. */
    static byte[] srtToVtt(Path srt) {
        String content;
        try {
            content = Files.readString(srt, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Failed to read subtitle file", e);
        }
        if (content.startsWith("﻿")) {
            content = content.substring(1);
        }
        StringBuilder vtt = new StringBuilder("WEBVTT\n\n");
        for (String line : content.split("\\r?\\n", -1)) {
            vtt.append(line.contains("-->") ? line.replace(',', '.') : line).append('\n');
        }
        return vtt.toString().getBytes(StandardCharsets.UTF_8);
    }
}
