package com.guitartutorial.api;

import com.guitartutorial.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OwnershipApiTest extends IntegrationTest {

    @Test
    void commentsArePublicButOnlyTheAuthorCanChangeThem() throws Exception {
        String tutorial = tutorialOnDisk(false);
        String other = tutorialOnDisk(false);
        TestUser alice = registerUser();
        TestUser bob = registerUser();

        long commentId = body(mvc.perform(alice.auth(post("/api/tutorials/" + tutorial + "/comments"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  Great lesson  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Great lesson"))
                .andExpect(jsonPath("$.userId").value(alice.id()))
                .andExpect(jsonPath("$.authorName").value(alice.username()))
                .andReturn()).get("id").asLong();

        String url = "/api/tutorials/" + tutorial + "/comments/" + commentId;
        mvc.perform(bob.auth(put(url)).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hacked\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(bob.auth(delete(url))).andExpect(status().isForbidden());
        // Same comment through another tutorial's URL does not exist
        mvc.perform(alice.auth(delete("/api/tutorials/" + other + "/comments/" + commentId)))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/tutorials/" + tutorial + "/comments"))
                .andExpect(jsonPath("$[0].editable").value(false));
        mvc.perform(alice.auth(get("/api/tutorials/" + tutorial + "/comments")))
                .andExpect(jsonPath("$[0].editable").value(true));

        mvc.perform(alice.auth(put(url)).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"edited\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("edited"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        mvc.perform(alice.auth(delete(url))).andExpect(status().isNoContent());
    }

    @Test
    void commentOnUnknownTutorialIs404AndBlankTextIs400() throws Exception {
        TestUser alice = registerUser();
        mvc.perform(alice.auth(post("/api/tutorials/nope-" + unique("x") + "/comments"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isNotFound());
        String tutorial = tutorialOnDisk(false);
        mvc.perform(alice.auth(post("/api/tutorials/" + tutorial + "/comments"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void annotationsArePrivate() throws Exception {
        String tutorial = tutorialOnDisk(true);
        TestUser alice = registerUser();
        TestUser bob = registerUser();
        String annotation = toJson(Map.of("pageNumber", 1, "x", 10, "y", 20, "width", 30, "height", 5,
                "content", "watch the bend", "type", "highlight", "color", "#ff0"));

        long id = body(mvc.perform(alice.auth(post("/api/tutorials/" + tutorial + "/annotations"))
                        .contentType(MediaType.APPLICATION_JSON).content(annotation))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asLong();

        mvc.perform(alice.auth(get("/api/tutorials/" + tutorial + "/annotations")))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(bob.auth(get("/api/tutorials/" + tutorial + "/annotations")))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(bob.auth(put("/api/tutorials/" + tutorial + "/annotations/" + id))
                        .contentType(MediaType.APPLICATION_JSON).content(annotation))
                .andExpect(status().isNotFound());
        mvc.perform(bob.auth(delete("/api/tutorials/" + tutorial + "/annotations/" + id)))
                .andExpect(status().isNotFound());
        mvc.perform(alice.auth(delete("/api/tutorials/" + tutorial + "/annotations/" + id)))
                .andExpect(status().isNoContent());
    }

    @Test
    void annotationValidation() throws Exception {
        String tutorial = tutorialOnDisk(true);
        TestUser alice = registerUser();
        mvc.perform(alice.auth(post("/api/tutorials/" + tutorial + "/annotations"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("pageNumber", 1, "x", -1, "y", 0, "width", 1, "height", 1,
                                "content", "x", "type", "text"))))
                .andExpect(status().isBadRequest());
        mvc.perform(alice.auth(post("/api/tutorials/" + tutorial + "/annotations"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("pageNumber", 1, "x", 1, "y", 0, "width", 1, "height", 1,
                                "content", "x", "type", "<script>"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void playlistsBelongToTheirOwner() throws Exception {
        String t1 = tutorialOnDisk(false);
        String t2 = tutorialOnDisk(false);
        TestUser alice = registerUser();
        TestUser bob = registerUser();

        long id = body(mvc.perform(alice.auth(post("/api/playlists"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Blues\"}"))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        mvc.perform(bob.auth(get("/api/playlists"))).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(bob.auth(get("/api/playlists/" + id))).andExpect(status().isNotFound());
        mvc.perform(bob.auth(delete("/api/playlists/" + id))).andExpect(status().isNotFound());
        mvc.perform(bob.auth(post("/api/playlists/" + id + "/tutorials"))
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(Map.of("tutorialId", t1))))
                .andExpect(status().isNotFound());

        String add = "/api/playlists/" + id + "/tutorials";
        mvc.perform(alice.auth(post(add)).contentType(MediaType.APPLICATION_JSON).content(toJson(Map.of("tutorialId", t1))))
                .andExpect(status().isCreated());
        mvc.perform(alice.auth(post(add)).contentType(MediaType.APPLICATION_JSON).content(toJson(Map.of("tutorialId", t2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tutorials[1].tutorialId").value(t2))
                .andExpect(jsonPath("$.tutorials[1].ordinalPosition").value(1));
        mvc.perform(alice.auth(post(add)).contentType(MediaType.APPLICATION_JSON).content(toJson(Map.of("tutorialId", t1))))
                .andExpect(status().isConflict());
        mvc.perform(alice.auth(post(add)).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("tutorialId", "missing-" + unique("x")))))
                .andExpect(status().isNotFound());

        mvc.perform(alice.auth(put(add)).contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("tutorialIds", java.util.List.of(t2, t1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tutorials[0].tutorialId").value(t2))
                .andExpect(jsonPath("$.tutorials[1].tutorialId").value(t1));

        mvc.perform(alice.auth(delete(add + "/" + t2))).andExpect(status().isNoContent());
        mvc.perform(alice.auth(get("/api/playlists/" + id)))
                .andExpect(jsonPath("$.tutorials", hasSize(1)))
                .andExpect(jsonPath("$.tutorials[0].ordinalPosition").value(0));
    }

    @Test
    void preferencesArePerUser() throws Exception {
        String tutorial = tutorialOnDisk(false);
        TestUser alice = registerUser();
        TestUser bob = registerUser();
        String url = "/api/tutorials/" + tutorial + "/preferences";

        mvc.perform(alice.auth(put(url)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficultyLevel\":\"Advanced\",\"favorite\":true}"))
                .andExpect(status().isOk());
        mvc.perform(alice.auth(get(url)))
                .andExpect(jsonPath("$.difficultyLevel").value("Advanced"))
                .andExpect(jsonPath("$.favorite").value(true));
        mvc.perform(bob.auth(get(url)))
                .andExpect(jsonPath("$.difficultyLevel").value("Beginner"))
                .andExpect(jsonPath("$.favorite").value(false));
        mvc.perform(alice.auth(get("/api/preferences"))).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(bob.auth(get("/api/preferences"))).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void userPreferencesValidateAndPartiallyUpdate() throws Exception {
        TestUser alice = registerUser();
        mvc.perform(alice.auth(get("/api/user/preferences"))).andExpect(jsonPath("$.theme").value("light"));
        mvc.perform(alice.auth(put("/api/user/preferences")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"theme\":\"dark\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("dark"));
        mvc.perform(alice.auth(put("/api/user/preferences")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemsPerPage\":50}"))
                .andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.itemsPerPage").value(50));
        mvc.perform(alice.auth(put("/api/user/preferences")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"theme\":\"neon\"}"))
                .andExpect(status().isBadRequest());
    }
}
