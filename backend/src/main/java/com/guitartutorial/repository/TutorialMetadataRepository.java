package com.guitartutorial.repository;

import com.guitartutorial.entity.TutorialMetadata;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TutorialMetadataRepository extends JpaRepository<TutorialMetadata, Long> {

    Optional<TutorialMetadata> findByTutorialId(String tutorialId);
}
