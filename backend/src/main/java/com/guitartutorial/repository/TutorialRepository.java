package com.guitartutorial.repository;

import com.guitartutorial.entity.Tutorial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TutorialRepository extends JpaRepository<Tutorial, String> {

    List<Tutorial> findByAvailableTrueOrderByDisplayNameAsc();

    List<Tutorial> findByAvailableTrue();
}
