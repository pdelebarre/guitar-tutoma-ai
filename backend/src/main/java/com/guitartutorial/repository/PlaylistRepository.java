package com.guitartutorial.repository;

import com.guitartutorial.entity.Playlist;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {

    @EntityGraph(attributePaths = "tutorials")
    List<Playlist> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    @EntityGraph(attributePaths = "tutorials")
    Optional<Playlist> findByIdAndUserId(Long id, Long userId);
}
