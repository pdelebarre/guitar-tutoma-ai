package com.guitartutorial.api;

import com.guitartutorial.repository.TutorialMetadataRepository;
import com.guitartutorial.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TutorialUploadApiTest extends IntegrationTest {

    @Autowired
    TutorialMetadataRepository metadataRepository;

    private static MockMultipartFile video(String name) {
        return new MockMultipartFile("video", name, "video/mp4", videoBytes());
    }

    private static MockMultipartFile pdf(String name) {
        return new MockMultipartFile("pdf", name, "application/pdf", pdfBytes("Blues in E, standard tuning"));
    }

    @Test
    void createWithFilesStoresFilesAndRunsJobs() throws Exception {
        TestUser user = registerUser();
        String id = unique("song");

        mvc.perform(user.auth(multipart("/api/tutorials").file(video("My Lesson.mp4")).file(pdf("tab.pdf"))
                        .param("tutorialId", id).param("displayName", "My Song")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayName").value("My Song"))
                .andExpect(jsonPath("$.videoFilename").value("My_Lesson.mp4"))
                .andExpect(jsonPath("$.jobs.length()").value(2));

        assertThat(TUTORIALS_DIR.resolve(id).resolve("My_Lesson.mp4")).exists();
        assertThat(TUTORIALS_DIR.resolve(id).resolve("My_Lesson.srt")).exists();

        mvc.perform(get("/api/tutorials/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("My Song"))
                .andExpect(jsonPath("$.hasTablature").value(true))
                .andExpect(jsonPath("$.hasSubtitle").value(true))
                .andExpect(jsonPath("$.subtitleStatus").value("READY"))
                .andExpect(jsonPath("$.metadataStatus").value("READY"));
        mvc.perform(get("/api/tutorials/" + id + "/metadata"))
                .andExpect(jsonPath("$.title").value("Test Song"))
                .andExpect(jsonPath("$.difficulty").value("Intermediate"));
        mvc.perform(get("/api/tutorials/" + id + "/jobs"))
                .andExpect(jsonPath("$[0].status").value("SUCCEEDED"));
    }

    @Test
    void reUploadingAPdfUpdatesTheExistingMetadata() throws Exception {
        TestUser user = registerUser();
        String id = tutorialOnDisk(false);

        mvc.perform(user.auth(multipart("/api/tutorials/" + id + "/upload-files").file(pdf("first.pdf"))))
                .andExpect(status().isOk());
        llmJson = "{\"title\": \"Second Title\", \"difficulty\": \"Advanced\"}";
        mvc.perform(user.auth(multipart("/api/tutorials/" + id + "/upload-files").file(pdf("second.pdf"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pdfFilename").value("second.pdf"));

        assertThat(metadataRepository.findAll().stream().filter(m -> m.getTutorialId().equals(id))).hasSize(1);
        mvc.perform(get("/api/tutorials/" + id + "/metadata"))
                .andExpect(jsonPath("$.title").value("Second Title"))
                .andExpect(jsonPath("$.tuning").doesNotExist());
        // The replaced PDF is gone, only the new one remains
        try (var files = Files.list(TUTORIALS_DIR.resolve(id))) {
            assertThat(files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".pdf")))
                    .containsExactly("second.pdf");
        }
    }

    @Test
    void pathTraversalIsImpossible() throws Exception {
        TestUser user = registerUser();
        String id = tutorialOnDisk(false);

        mvc.perform(user.auth(post("/api/tutorials/create").param("tutorialId", "../escape")))
                .andExpect(status().isBadRequest());
        mvc.perform(user.auth(multipart("/api/tutorials").file(video("a.mp4")).param("tutorialId", "..")))
                .andExpect(status().isBadRequest());

        mvc.perform(user.auth(multipart("/api/tutorials/" + id + "/upload-files")
                        .file(new MockMultipartFile("pdf", "../../../evil.pdf", "application/pdf", pdfBytes("x")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pdfFilename").value("evil.pdf"));
        assertThat(TUTORIALS_DIR.resolve(id).resolve("evil.pdf")).exists();
        assertThat(TUTORIALS_DIR.getParent().resolve("evil.pdf")).doesNotExist();

        mvc.perform(user.auth(multipart("/api/tutorials/" + id + "/upload-files")
                        .file(new MockMultipartFile("video", "..\\..\\x.mp4", "video/mp4", videoBytes()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.videoFilename").value("x.mp4"));
    }

    @Test
    void rejectsBadFiles() throws Exception {
        TestUser user = registerUser();
        String id = tutorialOnDisk(false);
        String url = "/api/tutorials/" + id + "/upload-files";

        mvc.perform(user.auth(multipart(url)
                        .file(new MockMultipartFile("pdf", "fake.pdf", "application/pdf", "not a pdf".getBytes()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The uploaded file is not a PDF document"));
        mvc.perform(user.auth(multipart(url)
                        .file(new MockMultipartFile("video", "clip.exe", "video/mp4", videoBytes()))))
                .andExpect(status().isBadRequest());
        mvc.perform(user.auth(multipart(url))).andExpect(status().isBadRequest());
        mvc.perform(user.auth(multipart("/api/tutorials/missing-" + unique("x") + "/upload-files").file(video("a.mp4"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void movVideosAreListed() throws Exception {
        TestUser user = registerUser();
        String id = unique("mov");
        mvc.perform(user.auth(multipart("/api/tutorials").file(video("take1.mov")).param("tutorialId", id)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/tutorials/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.videoFilename").value("take1.mov"));
    }

    @Test
    void reservedAndDuplicateIdsAreRejected() throws Exception {
        TestUser user = registerUser();
        mvc.perform(user.auth(post("/api/tutorials/create").param("tutorialId", "search")))
                .andExpect(status().isBadRequest());
        String id = unique("dup");
        mvc.perform(user.auth(post("/api/tutorials/create").param("tutorialId", id).param("displayName", "Dup")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Dup"));
        mvc.perform(user.auth(post("/api/tutorials/create").param("tutorialId", id)))
                .andExpect(status().isConflict());
        // Created but no video yet: not listed, but files can be added
        mvc.perform(get("/api/tutorials/" + id)).andExpect(status().isNotFound());
        mvc.perform(user.auth(multipart("/api/tutorials/" + id + "/upload-files").file(video("v.webm"))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/" + id)).andExpect(jsonPath("$.name").value("Dup"));
    }

    @Test
    void failedJobsAreRecordedAndCanBeRetried() throws Exception {
        TestUser user = registerUser();
        String id = tutorialOnDisk(true);

        scriptsFail = true;
        mvc.perform(user.auth(post("/api/tutorials/" + id + "/jobs/metadata")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorMessage").value("script failed"));
        mvc.perform(get("/api/tutorials/" + id)).andExpect(jsonPath("$.metadataStatus").value("FAILED"));

        scriptsFail = false;
        mvc.perform(user.auth(post("/api/tutorials/" + id + "/jobs/metadata")))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
        mvc.perform(get("/api/tutorials/" + id + "/jobs")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(user.auth(post("/api/tutorials/" + id + "/jobs/bogus"))).andExpect(status().isBadRequest());
    }

    @Test
    void tutorialsAddedOnDiskAppearAfterSyncAndRemovedOnesDisappear() throws Exception {
        String id = unique("manual");
        Path dir = Files.createDirectories(TUTORIALS_DIR.resolve(id));
        Files.write(dir.resolve("video.mkv"), videoBytes());
        mvc.perform(get("/api/tutorials/" + id)).andExpect(status().isNotFound());

        catalog.sync();
        mvc.perform(get("/api/tutorials/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(com.guitartutorial.service.TutorialCatalogService.toDisplayName(id)));

        Files.delete(dir.resolve("video.mkv"));
        Files.delete(dir);
        catalog.sync();
        mvc.perform(get("/api/tutorials/" + id)).andExpect(status().isNotFound());
    }
}
