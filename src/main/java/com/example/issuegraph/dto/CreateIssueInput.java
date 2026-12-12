package com.example.issuegraph.dto;

import com.example.issuegraph.entity.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateIssueInput(
        @NotNull Long projectId,
        @NotNull Long reporterId,
        Long assigneeId,
        @NotBlank String title,
        String description,
        Priority priority
) {
}
