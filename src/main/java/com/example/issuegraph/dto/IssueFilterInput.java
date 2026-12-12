package com.example.issuegraph.dto;

import com.example.issuegraph.entity.IssueStatus;
import com.example.issuegraph.entity.Priority;

public record IssueFilterInput(
        Long projectId,
        IssueStatus status,
        Priority priority,
        Long assigneeId
) {
}
