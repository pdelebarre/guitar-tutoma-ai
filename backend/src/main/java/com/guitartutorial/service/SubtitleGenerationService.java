package com.guitartutorial.service;

import com.guitartutorial.entity.JobType;
import com.guitartutorial.storage.TutorialStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.List;

/** Generates an SRT file next to the video with Faster-Whisper ({@code generate_subtitles.py}). */
@Service
public class SubtitleGenerationService implements JobHandler {

    private final TutorialStorage storage;
    private final TutorialCatalogService catalog;
    private final ProcessRunner processRunner;
    private final Path scriptsDirectory;
    private final String modelSize;
    private final String language;
    private final Duration timeout;

    public SubtitleGenerationService(
            TutorialStorage storage,
            TutorialCatalogService catalog,
            ProcessRunner processRunner,
            @Value("${scripts.directory:scripts}") String scriptsDirectory,
            @Value("${subtitles.model-size:base}") String modelSize,
            @Value("${subtitles.language:en}") String language,
            @Value("${subtitles.timeout-minutes:30}") long timeoutMinutes) {
        this.storage = storage;
        this.catalog = catalog;
        this.processRunner = processRunner;
        this.scriptsDirectory = Paths.get(scriptsDirectory).toAbsolutePath().normalize();
        this.modelSize = modelSize;
        this.language = language;
        this.timeout = Duration.ofMinutes(timeoutMinutes);
    }

    @Override
    public JobType type() {
        return JobType.SUBTITLES;
    }

    @Override
    public void run(String tutorialId) throws Exception {
        Path video = storage.findVideo(tutorialId)
                .orElseThrow(() -> new IllegalStateException("Tutorial has no video file"));
        Path srt = storage.subtitlePathFor(video);
        Path script = scriptsDirectory.resolve("generate_subtitles.py");
        if (!Files.isRegularFile(script)) {
            throw new IllegalStateException("Subtitle script not found: " + script);
        }

        processRunner.run(List.of(
                "python3", script.toString(),
                video.toString(), srt.toString(),
                "--model-size", modelSize,
                "--language", language), timeout, "whisper");

        if (!Files.isRegularFile(srt)) {
            throw new IllegalStateException("Subtitle generation produced no file");
        }
        catalog.refresh(tutorialId);
    }
}
