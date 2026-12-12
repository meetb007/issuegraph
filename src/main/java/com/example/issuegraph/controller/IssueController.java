package com.example.issuegraph.controller;

import com.example.issuegraph.dto.CreateIssueInput;
import com.example.issuegraph.dto.IssueFilterInput;
import com.example.issuegraph.exception.ResourceNotFoundException;
import com.example.issuegraph.entity.Comment;
import com.example.issuegraph.entity.Issue;
import com.example.issuegraph.entity.IssueStatus;
import com.example.issuegraph.entity.Priority;
import com.example.issuegraph.entity.Project;
import com.example.issuegraph.entity.User;
import com.example.issuegraph.repository.CommentRepository;
import com.example.issuegraph.repository.IssueRepository;
import com.example.issuegraph.repository.ProjectRepository;
import com.example.issuegraph.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class IssueController {

    private final IssueRepository issueRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;

    public IssueController(
            IssueRepository issueRepository,
            ProjectRepository projectRepository,
            UserRepository userRepository,
            CommentRepository commentRepository
    ) {
        this.issueRepository = issueRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
    }

    @QueryMapping
    public Issue issue(@Argument Long id) {
        return issueRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Issue", id));
    }

    @QueryMapping
    public List<Issue> issues(@Argument IssueFilterInput filter) {
        List<Issue> allIssues = issueRepository.findAll();
        if (filter == null) {
            return allIssues;
        }
        return allIssues.stream()
                .filter(issue -> filter.projectId() == null
                        || filter.projectId().equals(issue.getProjectId()))
                .filter(issue -> filter.status() == null || filter.status() == issue.getStatus())
                .filter(issue -> filter.priority() == null || filter.priority() == issue.getPriority())
                .filter(issue -> filter.assigneeId() == null
                        || filter.assigneeId().equals(issue.getAssigneeId()))
                .toList();
    }

    @MutationMapping
    public Issue createIssue(@Argument @Valid CreateIssueInput input) {
        Project project = projectRepository.findById(input.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project", input.projectId()));
        User reporter = userRepository.findById(input.reporterId())
                .orElseThrow(() -> new ResourceNotFoundException("User", input.reporterId()));

        User assignee = null;
        if (input.assigneeId() != null) {
            assignee = userRepository.findById(input.assigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", input.assigneeId()));
        }

        Issue issue = new Issue();
        issue.setProjectId(project.getId());
        issue.setReporterId(reporter.getId());
        issue.setAssigneeId(assignee != null ? assignee.getId() : null);
        issue.setTitle(input.title());
        issue.setDescription(input.description());
        issue.setStatus(IssueStatus.TODO);
        issue.setPriority(input.priority() != null ? input.priority() : Priority.MEDIUM);

        return issueRepository.save(issue);
    }

    @MutationMapping
    public Issue updateIssueStatus(@Argument Long id, @Argument IssueStatus status) {
        Issue issue = issueRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Issue", id));
        issue.setStatus(status);
        return issueRepository.save(issue);
    }

    @MutationMapping
    public Issue assignIssue(@Argument Long issueId, @Argument Long assigneeId) {
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue", issueId));
        if (assigneeId != null && !userRepository.existsById(assigneeId)) {
            throw new ResourceNotFoundException("User", assigneeId);
        }
        issue.setAssigneeId(assigneeId);
        return issueRepository.save(issue);
    }

    @BatchMapping(typeName = "Issue")
    public Map<Issue, Project> project(List<Issue> issues) {
        Set<Long> projectIds = issues.stream()
                .map(Issue::getProjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, Project> projectsById = projectRepository.findAllById(projectIds).stream()
                .collect(Collectors.toMap(Project::getId, Function.identity()));

        Map<Issue, Project> result = new HashMap<>();
        for (Issue issue : issues) {
            Project project = issue.getProjectId() != null ? projectsById.get(issue.getProjectId()) : null;
            result.put(issue, project);
        }
        return result;
    }

    @BatchMapping(typeName = "Issue")
    public Map<Issue, User> reporter(List<Issue> issues) {
        Set<Long> reporterIds = issues.stream()
                .map(Issue::getReporterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, User> usersById = userRepository.findAllById(reporterIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<Issue, User> result = new HashMap<>();
        for (Issue issue : issues) {
            User reporter = issue.getReporterId() != null ? usersById.get(issue.getReporterId()) : null;
            result.put(issue, reporter);
        }
        return result;
    }

    @BatchMapping(typeName = "Issue")
    public Map<Issue, User> assignee(List<Issue> issues) {
        Set<Long> assigneeIds = issues.stream()
                .map(Issue::getAssigneeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, User> usersById = assigneeIds.isEmpty()
                ? Collections.emptyMap()
                : userRepository.findAllById(assigneeIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<Issue, User> result = new HashMap<>();
        for (Issue issue : issues) {
            User assignee = issue.getAssigneeId() != null ? usersById.get(issue.getAssigneeId()) : null;
            result.put(issue, assignee);
        }
        return result;
    }

    @BatchMapping(typeName = "Issue")
    public Map<Issue, List<Comment>> comments(List<Issue> issues) {
        List<Long> issueIds = issues.stream()
                .map(Issue::getId)
                .toList();

        Map<Long, List<Comment>> commentsByIssueId = commentRepository.findByIssueIdIn(issueIds).stream()
                .collect(Collectors.groupingBy(Comment::getIssueId));

        return issues.stream()
                .collect(Collectors.toMap(
                        Function.identity(),
                        issue -> commentsByIssueId.getOrDefault(issue.getId(), Collections.emptyList())
                ));
    }
}
