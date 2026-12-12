package com.example.issuegraph.repository;

import com.example.issuegraph.entity.Issue;
import com.example.issuegraph.entity.IssueStatus;
import com.example.issuegraph.entity.Priority;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    List<Issue> findByProjectIdIn(Collection<Long> projectIds);

    @Query("""
            SELECT i FROM Issue i
            WHERE (:projectId IS NULL OR i.projectId = :projectId)
              AND (:status IS NULL OR i.status = :status)
              AND (:priority IS NULL OR i.priority = :priority)
              AND (:assigneeId IS NULL OR i.assigneeId = :assigneeId)
            """)
    List<Issue> findByFilter(
            @Param("projectId") Long projectId,
            @Param("status") IssueStatus status,
            @Param("priority") Priority priority,
            @Param("assigneeId") Long assigneeId);
}
