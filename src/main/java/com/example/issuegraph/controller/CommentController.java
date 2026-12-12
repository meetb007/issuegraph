package com.example.issuegraph.controller;

import com.example.issuegraph.dto.AddCommentInput;
import com.example.issuegraph.exception.ResourceNotFoundException;
import com.example.issuegraph.entity.Comment;
import com.example.issuegraph.entity.Issue;
import com.example.issuegraph.entity.User;
import com.example.issuegraph.repository.CommentRepository;
import com.example.issuegraph.repository.IssueRepository;
import com.example.issuegraph.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.stereotype.Controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class CommentController {

    private final CommentRepository commentRepository;
    private final IssueRepository issueRepository;
    private final UserRepository userRepository;

    public CommentController(
            CommentRepository commentRepository,
            IssueRepository issueRepository,
            UserRepository userRepository
    ) {
        this.commentRepository = commentRepository;
        this.issueRepository = issueRepository;
        this.userRepository = userRepository;
    }

    @MutationMapping
    public Comment addComment(@Argument @Valid AddCommentInput input) {
        Issue issue = issueRepository.findById(input.issueId())
                .orElseThrow(() -> new ResourceNotFoundException("Issue", input.issueId()));
        User author = userRepository.findById(input.authorId())
                .orElseThrow(() -> new ResourceNotFoundException("User", input.authorId()));

        Comment comment = new Comment();
        comment.setIssueId(issue.getId());
        comment.setAuthorId(author.getId());
        comment.setBody(input.body());

        return commentRepository.save(comment);
    }

    @BatchMapping(typeName = "Comment", field = "author")
    public Map<Comment, User> author(List<Comment> comments) {
        Set<Long> authorIds = comments.stream()
                .map(Comment::getAuthorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, User> usersById = userRepository.findAllById(authorIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<Comment, User> result = new HashMap<>();
        for (Comment comment : comments) {
            User author = comment.getAuthorId() != null ? usersById.get(comment.getAuthorId()) : null;
            result.put(comment, author);
        }
        return result;
    }
}
