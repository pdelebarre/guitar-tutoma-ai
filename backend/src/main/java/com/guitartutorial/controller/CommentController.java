package com.guitartutorial.controller;

import com.guitartutorial.dto.CommentDto;
import com.guitartutorial.dto.CreateCommentRequest;
import com.guitartutorial.security.CurrentUserId;
import com.guitartutorial.service.CommentService;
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

@RestController
@RequestMapping("/api/tutorials/{tutorialId}/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping
    public List<CommentDto> list(@PathVariable String tutorialId,
                                 @CurrentUserId(required = false) Long userId) {
        return commentService.list(tutorialId, userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto create(@PathVariable String tutorialId,
                             @Valid @RequestBody CreateCommentRequest request,
                             @CurrentUserId Long userId) {
        return commentService.create(tutorialId, request.text(), userId);
    }

    @PutMapping("/{commentId}")
    public CommentDto update(@PathVariable String tutorialId, @PathVariable Long commentId,
                             @Valid @RequestBody CreateCommentRequest request,
                             @CurrentUserId Long userId) {
        return commentService.update(tutorialId, commentId, request.text(), userId);
    }

    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String tutorialId, @PathVariable Long commentId,
                       @CurrentUserId Long userId) {
        commentService.delete(tutorialId, commentId, userId);
    }
}
