package com.guitartutorial.repository;

import com.guitartutorial.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findByTutorialIdOrderByCreatedAtDesc(String tutorialId);
}
