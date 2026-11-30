package com.guitartutorial.storage;

import com.guitartutorial.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TutorialStorageTest {

    @TempDir
    Path root;

    TutorialStorage storage;

    @BeforeEach
    void setUp() {
        storage = new TutorialStorage(root.toString(), List.of("mp4", ".MOV", "webm"), 1000, 1000);
    }

    @ParameterizedTest
    @ValueSource(strings = {"..", ".", "../x", "a/b", "a\\b", "", " ", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx", "name with space", "%2e%2e"})
    void rejectsUnsafeIds(String id) {
        assertThat(TutorialStorage.isValidId(id)).isFalse();
        assertThatThrownBy(() -> storage.tutorialDir(id)).isInstanceOf(ValidationException.class);
    }

    @Test
    void reservedIdsCannotBeCreated() {
        assertThatThrownBy(() -> TutorialStorage.requireValidNewId("Search")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> TutorialStorage.requireValidNewId("create")).isInstanceOf(ValidationException.class);
    }

    @Test
    void tutorialDirIsADirectChildOfRoot() {
        assertThat(storage.tutorialDir("my_song-1")).isEqualTo(root.toAbsolutePath().normalize().resolve("my_song-1"));
    }

    @ParameterizedTest
    @CsvSource({
            "../../etc/passwd.pdf, passwd.pdf",
            "..\\..\\win.pdf, win.pdf",
            "My Tab (v2).pdf, My_Tab__v2_.pdf",
            ".hidden.pdf, hidden.pdf",
            "....pdf, tablature.pdf",
            "naïve.PDF, na_ve.pdf",
    })
    void sanitizesFilenames(String original, String expected) {
        assertThat(TutorialStorage.sanitizeFilename(original, "tablature")).isEqualTo(expected);
    }

    @Test
    void videoExtensionsComeFromConfigurationCaseInsensitively() {
        assertThat(storage.isVideo("a.mov")).isTrue();
        assertThat(storage.isVideo("A.MP4")).isTrue();
        assertThat(storage.isVideo("a.avi")).isFalse();
        assertThat(storage.isVideo("mp4")).isFalse();
    }

    @Test
    void listsOnlyDirectoriesWithValidNames() throws Exception {
        Files.createDirectories(root.resolve("good-one"));
        Files.createDirectories(root.resolve("bad name"));
        Files.writeString(root.resolve("file.txt"), "x");
        assertThat(storage.listTutorialIds()).containsExactly("good-one");
    }

    @Test
    void findsFilesByKindIgnoringHiddenFiles() throws Exception {
        Path dir = Files.createDirectories(root.resolve("t"));
        Files.writeString(dir.resolve(".upload-123.tmp.mp4"), "x");
        Files.writeString(dir.resolve("b.webm"), "x");
        Files.writeString(dir.resolve("a.mp4"), "x");
        Files.writeString(dir.resolve("tab.pdf"), "x");
        assertThat(storage.findVideo("t")).get().extracting(p -> p.getFileName().toString()).isEqualTo("a.mp4");
        assertThat(storage.findPdf("t")).isPresent();
        assertThat(storage.findSubtitle("t")).isEmpty();
        assertThat(storage.subtitlePathFor(dir.resolve("a.mp4")).getFileName().toString()).isEqualTo("a.srt");
    }
}
