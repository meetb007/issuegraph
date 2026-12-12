package com.example.issuegraph.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AddCommentInput(
        @NotNull Long issueId,
        @NotNull Long authorId,
        @NotBlank String body
) {
}
