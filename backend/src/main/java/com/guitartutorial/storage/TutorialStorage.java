package com.guitartutorial.storage;

import com.guitartutorial.exception.ConflictException;
import com.guitartutorial.exception.PayloadTooLargeException;
import com.guitartutorial.exception.StorageException;
import com.guitartutorial.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The only class that touches the tutorials directory. Every path it hands out is
 * validated to stay inside that directory, and it owns the rules for which files count
 * as video, tablature and subtitles.
 */
@Component
public class TutorialStorage {

    private static final Logger log = LoggerFactory.getLogger(TutorialStorage.class);

    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,100}");
    /** Ids that would collide with literal routes under /api/tutorials. */
    private static final Set<String> RESERVED_IDS = Set.of("search", "create");
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final int MAX_FILENAME_LENGTH = 150;

    private final Path root;
    private final Set<String> videoExtensions;
    private final long maxVideoSize;
    private final long maxPdfSize;

    public TutorialStorage(
            @Value("${tutorials.directory}") String directory,
            @Value("${upload.video-extensions:mp4,mkv,webm,avi,mov}") List<String> videoExtensions,
            @Value("${upload.max-video-size:524288000}") long maxVideoSize,
            @Value("${upload.max-pdf-size:52428800}") long maxPdfSize) {
        this.root = Paths.get(directory).toAbsolutePath().normalize();
        this.videoExtensions = videoExtensions.stream()
                .map(e -> e.trim().toLowerCase(Locale.ROOT).replaceFirst("^\\.", ""))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.maxVideoSize = maxVideoSize;
        this.maxPdfSize = maxPdfSize;
    }

    public Path root() {
        return root;
    }

    public Set<String> videoExtensions() {
        return videoExtensions;
    }

    // ---- ids and paths ---------------------------------------------------------------

    public static boolean isValidId(String id) {
        return id != null && ID_PATTERN.matcher(id).matches();
    }

    public static void requireValidId(String id) {
        if (!isValidId(id)) {
            throw new ValidationException(
                    "Tutorial ID must be 1-100 letters, digits, hyphens or underscores");
        }
    }

    /** Validates an id chosen for a new tutorial (also rejects ids that clash with routes). */
    public static void requireValidNewId(String id) {
        requireValidId(id);
        if (RESERVED_IDS.contains(id.toLowerCase(Locale.ROOT))) {
            throw new ValidationException("'" + id + "' is a reserved name");
        }
    }

    /** The directory of a tutorial, guaranteed to be a direct child of the root. */
    public Path tutorialDir(String id) {
        requireValidId(id);
        Path dir = root.resolve(id).normalize();
        if (!dir.getParent().equals(root)) {
            throw new ValidationException("Invalid tutorial ID");
        }
        return dir;
    }

    public boolean exists(String id) {
        return isValidId(id) && Files.isDirectory(tutorialDir(id));
    }

    public void ensureRoot() {
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new StorageException("Tutorials directory is not accessible", e);
        }
        if (!Files.isDirectory(root) || !Files.isReadable(root)) {
            throw new StorageException("Tutorials directory is not accessible: " + root, null);
        }
    }

    /** Names of all sub-directories of the root that are valid tutorial ids. */
    public List<String> listTutorialIds() {
        ensureRoot();
        List<String> ids = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root, Files::isDirectory)) {
            for (Path dir : stream) {
                String name = dir.getFileName().toString();
                if (isValidId(name)) {
                    ids.add(name);
                } else {
                    log.debug("Skipping directory with unsupported name: {}", name);
                }
            }
        } catch (IOException e) {
            throw new StorageException("Failed to scan tutorials directory", e);
        }
        return ids;
    }

    public void createTutorialDir(String id) {
        requireValidNewId(id);
        ensureRoot();
        Path dir = tutorialDir(id);
        try {
            Files.createDirectory(dir);
        } catch (java.nio.file.FileAlreadyExistsException e) {
            throw new ConflictException("Tutorial already exists: " + id);
        } catch (IOException e) {
            throw new StorageException("Failed to create tutorial directory", e);
        }
    }

    // ---- file kinds ------------------------------------------------------------------

    public boolean isVideo(String filename) {
        return videoExtensions.contains(extension(filename));
    }

    public static boolean isPdf(String filename) {
        return "pdf".equals(extension(filename));
    }

    public static boolean isSubtitle(String filename) {
        return "srt".equals(extension(filename));
    }

    public Optional<Path> findVideo(String id) {
        return findFirst(id, p -> isVideo(p.getFileName().toString()));
    }

    public Optional<Path> findPdf(String id) {
        return findFirst(id, p -> isPdf(p.getFileName().toString()));
    }

    public Optional<Path> findSubtitle(String id) {
        return findFirst(id, p -> isSubtitle(p.getFileName().toString()));
    }

    /** Where the generated SRT for this video goes: same name, .srt extension. */
    public Path subtitlePathFor(Path video) {
        String name = video.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return video.resolveSibling((dot > 0 ? name.substring(0, dot) : name) + ".srt");
    }

    private Optional<Path> findFirst(String id, Predicate<Path> filter) {
        Path dir = tutorialDir(id);
        if (!Files.isDirectory(dir)) {
            return Optional.empty();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().startsWith("."))
                    .filter(filter)
                    .min(Comparator.comparing(p -> p.getFileName().toString()));
        } catch (IOException e) {
            throw new StorageException("Failed to read tutorial directory", e);
        }
    }

    // ---- uploads ---------------------------------------------------------------------

    /** Stores a new video, replacing the previous video and its (now stale) subtitles. */
    public Path storeVideo(String id, MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original == null || !isVideo(original)) {
            throw new ValidationException("Invalid video file. Supported formats: "
                    + String.join(", ", videoExtensions.stream().sorted().toList()));
        }
        if (file.getSize() > maxVideoSize) {
            throw new PayloadTooLargeException("Video file too large. Maximum size is "
                    + (maxVideoSize / (1024 * 1024)) + " MB");
        }
        Path dir = existingDir(id);
        Path target = dir.resolve(sanitizeFilename(original, "lesson"));
        store(file, target);
        deleteOthers(dir, target, p -> isVideo(p.getFileName().toString()) || isSubtitle(p.getFileName().toString()));
        return target;
    }

    /** Stores a new tablature PDF, replacing the previous one. */
    public Path storePdf(String id, MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original == null || !isPdf(original)) {
            throw new ValidationException("Invalid PDF file. Only .pdf files are accepted");
        }
        if (file.getSize() > maxPdfSize) {
            throw new PayloadTooLargeException("PDF file too large. Maximum size is "
                    + (maxPdfSize / (1024 * 1024)) + " MB");
        }
        if (!hasPdfSignature(file)) {
            throw new ValidationException("The uploaded file is not a PDF document");
        }
        Path dir = existingDir(id);
        Path target = dir.resolve(sanitizeFilename(original, "tablature"));
        store(file, target);
        deleteOthers(dir, target, p -> isPdf(p.getFileName().toString()));
        return target;
    }

    private Path existingDir(String id) {
        Path dir = tutorialDir(id);
        if (!Files.isDirectory(dir)) {
            throw new com.guitartutorial.exception.TutorialNotFoundException(id);
        }
        return dir;
    }

    /** Writes to a temporary file first so a failed upload never leaves a truncated file. */
    private void store(MultipartFile file, Path target) {
        if (!target.normalize().getParent().equals(target.getParent())) {
            throw new ValidationException("Invalid filename");
        }
        Path temp = null;
        try {
            temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            log.info("Stored {} ({} bytes)", root.relativize(target), file.getSize());
        } catch (IOException e) {
            throw new StorageException("Failed to store uploaded file", e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // best effort
                }
            }
        }
    }

    private void deleteOthers(Path dir, Path keep, Predicate<Path> filter) {
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : files.filter(Files::isRegularFile).filter(filter).filter(p -> !p.equals(keep)).toList()) {
                Files.deleteIfExists(p);
                log.info("Removed replaced file {}", root.relativize(p));
            }
        } catch (IOException e) {
            throw new StorageException("Failed to clean up replaced files", e);
        }
    }

    private static boolean hasPdfSignature(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(1024);
            outer:
            for (int i = 0; i + PDF_MAGIC.length <= head.length; i++) {
                for (int j = 0; j < PDF_MAGIC.length; j++) {
                    if (head[i + j] != PDF_MAGIC[j]) {
                        continue outer;
                    }
                }
                return true;
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Reduces a client-supplied filename to a safe base name: path components are
     * dropped, unusual characters replaced and leading dots removed.
     */
    public static String sanitizeFilename(String original, String fallbackBase) {
        String ext = extension(original);
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        String base = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
        base = base.replaceAll("[^A-Za-z0-9._-]", "_").replaceAll("^[._]+", "");
        if (base.isEmpty()) {
            base = fallbackBase;
        }
        int maxBase = MAX_FILENAME_LENGTH - ext.length() - 1;
        if (base.length() > maxBase) {
            base = base.substring(0, maxBase);
        }
        return ext.isEmpty() ? base : base + "." + ext;
    }

    static String extension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        if (dot <= slash || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
