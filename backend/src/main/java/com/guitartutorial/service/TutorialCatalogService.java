package com.guitartutorial.service;

import com.guitartutorial.dto.TutorialInfo;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.ProcessingStatus;
import com.guitartutorial.entity.Tutorial;
import com.guitartutorial.exception.ConflictException;
import com.guitartutorial.exception.TutorialNotFoundException;
import com.guitartutorial.repository.TutorialRepository;
import com.guitartutorial.storage.TutorialStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The catalogue of tutorials, stored in the database and kept in sync with the
 * tutorials directory: at startup, on a schedule (for files copied in by hand) and
 * right after every upload or processing job.
 */
@Service
public class TutorialCatalogService {

    private static final Logger log = LoggerFactory.getLogger(TutorialCatalogService.class);

    private final TutorialRepository tutorialRepository;
    private final TutorialStorage storage;

    public TutorialCatalogService(TutorialRepository tutorialRepository, TutorialStorage storage) {
        this.tutorialRepository = tutorialRepository;
        this.storage = storage;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(0)
    public void syncOnStartup() {
        sync();
    }

    @Scheduled(fixedDelayString = "${tutorials.rescan-interval-ms:300000}",
               initialDelayString = "${tutorials.rescan-interval-ms:300000}")
    public void scheduledSync() {
        try {
            sync();
        } catch (RuntimeException e) {
            log.warn("Scheduled tutorial sync failed: {}", e.getMessage());
        }
    }

    /** Reconciles every tutorial row with the directory contents. */
    @Transactional
    public synchronized void sync() {
        List<String> onDisk = storage.listTutorialIds();
        Set<String> seen = new HashSet<>(onDisk);
        onDisk.forEach(this::refresh);
        for (Tutorial t : tutorialRepository.findByAvailableTrue()) {
            if (!seen.contains(t.getId())) {
                t.setAvailable(false);
                t.setUpdatedAt(LocalDateTime.now());
                log.info("Tutorial '{}' is no longer on disk; marked unavailable", t.getId());
            }
        }
        log.debug("Tutorial sync complete: {} directories", onDisk.size());
    }

    /** Re-reads one tutorial directory and updates (or creates) its row. */
    @Transactional
    public Tutorial refresh(String id) {
        Tutorial tutorial = tutorialRepository.findById(id)
                .orElseGet(() -> new Tutorial(id, toDisplayName(id), null));
        boolean dirExists = storage.exists(id);
        Optional<Path> video = dirExists ? storage.findVideo(id) : Optional.empty();
        Optional<Path> pdf = dirExists ? storage.findPdf(id) : Optional.empty();
        Optional<Path> subtitle = dirExists ? storage.findSubtitle(id) : Optional.empty();

        tutorial.setVideoFilename(video.map(TutorialCatalogService::fileName).orElse(null));
        tutorial.setPdfFilename(pdf.map(TutorialCatalogService::fileName).orElse(null));
        tutorial.setSubtitleFilename(subtitle.map(TutorialCatalogService::fileName).orElse(null));
        tutorial.setAvailable(video.isPresent());

        if (subtitle.isPresent()) {
            tutorial.setSubtitleStatus(ProcessingStatus.READY);
        } else if (tutorial.getSubtitleStatus() == ProcessingStatus.READY) {
            tutorial.setSubtitleStatus(ProcessingStatus.NONE);
        }
        if (pdf.isEmpty() && tutorial.getMetadataStatus() != ProcessingStatus.NONE
                && !tutorial.getMetadataStatus().equals(ProcessingStatus.RUNNING)) {
            tutorial.setMetadataStatus(ProcessingStatus.NONE);
        }
        tutorial.setUpdatedAt(LocalDateTime.now());
        return tutorialRepository.save(tutorial);
    }

    /** Creates the directory and catalogue row for a new tutorial. */
    @Transactional
    public Tutorial create(String id, String displayName, Long userId) {
        TutorialStorage.requireValidNewId(id);
        Optional<Tutorial> existing = tutorialRepository.findById(id);
        if (existing.isPresent() && existing.get().isAvailable()) {
            throw new ConflictException("Tutorial already exists: " + id);
        }
        storage.createTutorialDir(id);
        Tutorial tutorial = existing.orElseGet(() -> new Tutorial(id, toDisplayName(id), userId));
        if (displayName != null && !displayName.isBlank()) {
            tutorial.setDisplayName(displayName.trim());
        }
        tutorial.setCreatedBy(userId);
        tutorial.setUpdatedAt(LocalDateTime.now());
        log.info("Tutorial '{}' created by user {}", id, userId);
        return tutorialRepository.save(tutorial);
    }

    @Transactional(readOnly = true)
    public List<TutorialInfo> list() {
        return tutorialRepository.findByAvailableTrueOrderByDisplayNameAsc().stream()
                .map(TutorialCatalogService::toInfo)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<TutorialInfo> find(String id) {
        return findEntity(id).map(TutorialCatalogService::toInfo);
    }

    /** An available tutorial, or 404. */
    @Transactional(readOnly = true)
    public Tutorial require(String id) {
        return findEntity(id).orElseThrow(() -> new TutorialNotFoundException(id));
    }

    /** A tutorial row whose directory exists, even if it has no video yet (e.g. just created). */
    @Transactional(readOnly = true)
    public Tutorial requireExisting(String id) {
        if (!TutorialStorage.isValidId(id) || !storage.exists(id)) {
            throw new TutorialNotFoundException(id);
        }
        return tutorialRepository.findById(id).orElseGet(() -> refresh(id));
    }

    @Transactional(readOnly = true)
    public Map<String, Tutorial> findAll(Collection<String> ids) {
        return tutorialRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Tutorial::getId, Function.identity()));
    }

    @Transactional
    public void updateStatus(String id, JobType type, ProcessingStatus status) {
        tutorialRepository.findById(id).ifPresent(t -> {
            t.setStatus(type, status);
            t.setUpdatedAt(LocalDateTime.now());
        });
    }

    private Optional<Tutorial> findEntity(String id) {
        if (!TutorialStorage.isValidId(id)) {
            return Optional.empty();
        }
        return tutorialRepository.findById(id).filter(Tutorial::isAvailable);
    }

    public static TutorialInfo toInfo(Tutorial t) {
        return new TutorialInfo(
                t.getId(),
                t.getDisplayName(),
                t.getVideoFilename(),
                t.getSubtitleStatus() != ProcessingStatus.FAILED,
                t.getPdfFilename() != null,
                t.getSubtitleStatus(),
                t.getMetadataStatus());
    }

    /** "my-first_song" becomes "My First Song". */
    public static String toDisplayName(String directoryName) {
        StringBuilder sb = new StringBuilder();
        for (String word : directoryName.split("[-_]+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.isEmpty() ? directoryName : sb.toString();
    }

    private static String fileName(Path p) {
        return p.getFileName().toString();
    }
}
