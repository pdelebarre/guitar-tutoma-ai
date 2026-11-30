package com.guitartutorial.repository;

import com.guitartutorial.entity.Annotation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnnotationRepository extends JpaRepository<Annotation, Long> {

    List<Annotation> findByTutorialIdAndUserIdOrderByIdAsc(String tutorialId, Long userId);
}
