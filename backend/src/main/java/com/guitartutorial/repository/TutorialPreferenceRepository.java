package com.guitartutorial.repository;

import com.guitartutorial.entity.TutorialPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TutorialPreferenceRepository extends JpaRepository<TutorialPreference, Long> {

    Optional<TutorialPreference> findByUserIdAndTutorialId(Long userId, String tutorialId);

    List<TutorialPreference> findByUserId(Long userId);
}
