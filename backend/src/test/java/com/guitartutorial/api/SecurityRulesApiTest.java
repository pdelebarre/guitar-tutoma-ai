package com.guitartutorial.api;

import com.guitartutorial.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityRulesApiTest extends IntegrationTest {

    @Test
    void publicReadEndpointsNeedNoLogin() throws Exception {
        String id = tutorialOnDisk(true);
        mvc.perform(get("/api/tutorials")).andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/" + id)).andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/" + id + "/video")).andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/" + id + "/tablature")).andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/" + id + "/comments")).andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/" + id + "/jobs")).andExpect(status().isOk());
        mvc.perform(get("/api/tutorials/search/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void everythingElseRequiresLogin() throws Exception {
        String id = tutorialOnDisk(false);
        mvc.perform(get("/api/playlists")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/user/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tutorials/" + id + "/annotations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tutorials/" + id + "/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tutorials/" + id + "/comments")
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/tutorials/" + id + "/comments/1")
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/tutorials/" + id + "/comments/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tutorials/create").param("tutorialId", unique("t")))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/tutorials/" + id + "/upload-files")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tutorials/" + id + "/jobs/subtitles")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownTutorialIs404AndInvalidIdIs404() throws Exception {
        mvc.perform(get("/api/tutorials/does-not-exist")).andExpect(status().isNotFound());
        mvc.perform(get("/api/tutorials/..%2F..%2Fetc")).andExpect(status().is4xxClientError());
    }
}
