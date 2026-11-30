package com.guitartutorial.controller;

import com.guitartutorial.dto.AnnotationDto;
import com.guitartutorial.dto.CreateAnnotationRequest;
import com.guitartutorial.security.CurrentUserId;
import com.guitartutorial.service.AnnotationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The signed-in user's own annotations on a tutorial's PDF. */
@RestController
@RequestMapping("/api/tutorials/{tutorialId}/annotations")
public class AnnotationController {

    private final AnnotationService annotationService;

    public AnnotationController(AnnotationService annotationService) {
        this.annotationService = annotationService;
    }

    @GetMapping
    public List<AnnotationDto> list(@PathVariable String tutorialId, @CurrentUserId Long userId) {
        return annotationService.list(tutorialId, userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnnotationDto create(@PathVariable String tutorialId,
                                @Valid @RequestBody CreateAnnotationRequest request,
                                @CurrentUserId Long userId) {
        return annotationService.create(tutorialId, request, userId);
    }

    @PutMapping("/{annotationId}")
    public AnnotationDto update(@PathVariable String tutorialId, @PathVariable Long annotationId,
                                @Valid @RequestBody CreateAnnotationRequest request,
                                @CurrentUserId Long userId) {
        return annotationService.update(tutorialId, annotationId, request, userId);
    }

    @DeleteMapping("/{annotationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String tutorialId, @PathVariable Long annotationId,
                       @CurrentUserId Long userId) {
        annotationService.delete(tutorialId, annotationId, userId);
    }
}
