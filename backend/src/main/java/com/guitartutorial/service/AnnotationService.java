package com.guitartutorial.service;

import com.guitartutorial.dto.AnnotationDto;
import com.guitartutorial.dto.CreateAnnotationRequest;
import com.guitartutorial.entity.Annotation;
import com.guitartutorial.exception.ResourceNotFoundException;
import com.guitartutorial.repository.AnnotationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Private PDF annotations: every user sees and changes only their own. */
@Service
public class AnnotationService {

    private final AnnotationRepository annotationRepository;
    private final TutorialCatalogService catalog;

    public AnnotationService(AnnotationRepository annotationRepository, TutorialCatalogService catalog) {
        this.annotationRepository = annotationRepository;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<AnnotationDto> list(String tutorialId, Long userId) {
        catalog.require(tutorialId);
        return annotationRepository.findByTutorialIdAndUserIdOrderByIdAsc(tutorialId, userId).stream()
                .map(AnnotationService::toDto).toList();
    }

    @Transactional
    public AnnotationDto create(String tutorialId, CreateAnnotationRequest request, Long userId) {
        catalog.require(tutorialId);
        Annotation annotation = new Annotation(tutorialId, userId);
        apply(annotation, request);
        return toDto(annotationRepository.save(annotation));
    }

    @Transactional
    public AnnotationDto update(String tutorialId, Long annotationId, CreateAnnotationRequest request, Long userId) {
        Annotation annotation = findOwned(tutorialId, annotationId, userId);
        apply(annotation, request);
        return toDto(annotation);
    }

    @Transactional
    public void delete(String tutorialId, Long annotationId, Long userId) {
        annotationRepository.delete(findOwned(tutorialId, annotationId, userId));
    }

    /** Someone else's annotation is reported as missing, so ids can't be probed. */
    private Annotation findOwned(String tutorialId, Long annotationId, Long userId) {
        return annotationRepository.findById(annotationId)
                .filter(a -> a.getTutorialId().equals(tutorialId) && userId.equals(a.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Annotation not found"));
    }

    private static void apply(Annotation a, CreateAnnotationRequest r) {
        a.update(r.pageNumber(), r.x(), r.y(), r.width(), r.height(),
                r.content(), r.type(), r.strokeData(), r.color());
    }

    private static AnnotationDto toDto(Annotation a) {
        return new AnnotationDto(a.getId(), a.getTutorialId(), a.getPageNumber(), a.getX(), a.getY(),
                a.getWidth(), a.getHeight(), a.getContent(), a.getType(), a.getStrokeData(),
                a.getColor(), a.getCreatedAt());
    }
}
