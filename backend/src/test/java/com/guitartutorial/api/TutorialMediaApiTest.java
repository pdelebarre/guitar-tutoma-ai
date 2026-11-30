package com.guitartutorial.api;

import com.guitartutorial.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TutorialMediaApiTest extends IntegrationTest {

    @Test
    void videoWithoutRangeReturnsTheWholeFile() throws Exception {
        String id = tutorialOnDisk(false);
        byte[] body = mvc.perform(get("/api/tutorials/" + id + "/video"))
                .andExpect(status().isOk())
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(content().contentType("video/mp4"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(body).isEqualTo(videoBytes());
    }

    @Test
    void videoWithRangeReturnsPartialContent() throws Exception {
        String id = tutorialOnDisk(false);
        byte[] body = mvc.perform(get("/api/tutorials/" + id + "/video").header("Range", "bytes=10-19"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 10-19/4096"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(body).hasSize(10).startsWith(videoBytes()[10]);
    }

    @Test
    void tablatureIsServedAsPdfOr404() throws Exception {
        String withPdf = tutorialOnDisk(true);
        String withoutPdf = tutorialOnDisk(false);
        mvc.perform(get("/api/tutorials/" + withPdf + "/tablature"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
        mvc.perform(get("/api/tutorials/" + withoutPdf + "/tablature"))
                .andExpect(status().isNotFound());
    }

    @Test
    void existingSrtIsConvertedToVtt() throws Exception {
        String id = tutorialOnDisk(false);
        Files.writeString(TUTORIALS_DIR.resolve(id).resolve("lesson.srt"),
                "﻿1\r\n00:00:01,000 --> 00:00:02,500\r\nHello\r\n");
        String vtt = mvc.perform(get("/api/tutorials/" + id + "/subtitle"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/vtt"))
                .andReturn().getResponse().getContentAsString();
        assertThat(vtt).startsWith("WEBVTT\n\n1\n00:00:01.000 --> 00:00:02.500\nHello\n");
    }

    @Test
    void missingSubtitlesAreGeneratedOnFirstRequest() throws Exception {
        String id = tutorialOnDisk(false);
        // The (synchronous in tests) job runs during this request; clients see "not ready" and poll.
        mvc.perform(get("/api/tutorials/" + id + "/subtitle"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.subtitleStatus").value("PENDING"));
        mvc.perform(get("/api/tutorials/" + id + "/subtitle")).andExpect(status().isOk());
    }

    @Test
    void failedGenerationIsReportedAndNotRetriedAutomatically() throws Exception {
        String id = tutorialOnDisk(false);
        scriptsFail = true;
        mvc.perform(get("/api/tutorials/" + id + "/subtitle")).andExpect(status().isNotFound());
        mvc.perform(get("/api/tutorials/" + id + "/subtitle"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.subtitleStatus").value("FAILED"));
        mvc.perform(get("/api/tutorials/" + id))
                .andExpect(jsonPath("$.hasSubtitle").value(false))
                .andExpect(jsonPath("$.subtitleStatus").value("FAILED"));
        mvc.perform(get("/api/tutorials/" + id + "/jobs")).andExpect(jsonPath("$.length()").value(1));
    }
}
