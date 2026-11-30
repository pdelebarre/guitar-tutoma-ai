package com.guitartutorial.controller;

import com.guitartutorial.service.TutorialMediaService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tutorial files. Returning a {@link Resource} lets Spring MVC handle HTTP Range
 * requests: a request with a Range header gets 206 Partial Content with a correct
 * Content-Range, a request without one gets the whole file with 200.
 */
@RestController
@RequestMapping("/api/tutorials/{id}")
public class TutorialMediaController {

    private static final MediaType VTT = MediaType.parseMediaType("text/vtt;charset=UTF-8");

    private final TutorialMediaService mediaService;

    public TutorialMediaController(TutorialMediaService mediaService) {
        this.mediaService = mediaService;
    }

    @GetMapping("/video")
    public ResponseEntity<Resource> video(@PathVariable String id) {
        Resource video = mediaService.video(id);
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(video).orElse(MediaType.APPLICATION_OCTET_STREAM))
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .body(video);
    }

    @GetMapping("/tablature")
    public ResponseEntity<Resource> tablature(@PathVariable String id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .body(mediaService.tablature(id));
    }

    @GetMapping("/subtitle")
    public ResponseEntity<Resource> subtitle(@PathVariable String id) {
        return ResponseEntity.ok()
                .contentType(VTT)
                .cacheControl(CacheControl.noCache())
                .body(mediaService.subtitles(id));
    }
}
