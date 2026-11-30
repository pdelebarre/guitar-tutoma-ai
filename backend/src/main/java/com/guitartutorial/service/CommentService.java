package com.guitartutorial.service;

import com.guitartutorial.dto.CommentDto;
import com.guitartutorial.entity.Comment;
import com.guitartutorial.entity.User;
import com.guitartutorial.exception.ForbiddenException;
import com.guitartutorial.exception.ResourceNotFoundException;
import com.guitartutorial.repository.CommentRepository;
import com.guitartutorial.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Public comments on a tutorial. Anyone can read them; only the author can edit or delete. */
@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final TutorialCatalogService catalog;

    public CommentService(CommentRepository commentRepository, UserRepository userRepository,
                          TutorialCatalogService catalog) {
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<CommentDto> list(String tutorialId, Long currentUserId) {
        catalog.require(tutorialId);
        List<Comment> comments = commentRepository.findByTutorialIdOrderByCreatedAtDesc(tutorialId);
        Map<Long, User> authors = userRepository.findAllById(
                        comments.stream().map(Comment::getUserId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        return comments.stream().map(c -> toDto(c, authors.get(c.getUserId()), currentUserId)).toList();
    }

    @Transactional
    public CommentDto create(String tutorialId, String text, Long userId) {
        catalog.require(tutorialId);
        Comment saved = commentRepository.save(new Comment(tutorialId, userId, text.trim()));
        return toDto(saved, userRepository.findById(userId).orElse(null), userId);
    }

    @Transactional
    public CommentDto update(String tutorialId, Long commentId, String text, Long userId) {
        Comment comment = findOwned(tutorialId, commentId, userId);
        comment.edit(text.trim());
        return toDto(comment, userRepository.findById(userId).orElse(null), userId);
    }

    @Transactional
    public void delete(String tutorialId, Long commentId, Long userId) {
        commentRepository.delete(findOwned(tutorialId, commentId, userId));
    }

    private Comment findOwned(String tutorialId, Long commentId, Long userId) {
        Comment comment = commentRepository.findById(commentId)
                .filter(c -> c.getTutorialId().equals(tutorialId))
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        if (!userId.equals(comment.getUserId())) {
            throw new ForbiddenException("You can only change your own comments");
        }
        return comment;
    }

    private static CommentDto toDto(Comment c, User author, Long currentUserId) {
        String authorName = author == null ? null
                : (author.getDisplayName() != null ? author.getDisplayName() : author.getUsername());
        return new CommentDto(c.getId(), c.getTutorialId(), c.getText(), c.getCreatedAt(), c.getUpdatedAt(),
                c.getUserId(), authorName, currentUserId != null && currentUserId.equals(c.getUserId()));
    }
}
