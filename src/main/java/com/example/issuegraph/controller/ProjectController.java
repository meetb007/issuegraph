package com.example.issuegraph.controller;

import com.example.issuegraph.exception.ResourceNotFoundException;
import com.example.issuegraph.entity.Issue;
import com.example.issuegraph.entity.Project;
import com.example.issuegraph.repository.IssueRepository;
import com.example.issuegraph.repository.ProjectRepository;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class ProjectController {

    private final ProjectRepository projectRepository;
    private final IssueRepository issueRepository;

    public ProjectController(ProjectRepository projectRepository, IssueRepository issueRepository) {
        this.projectRepository = projectRepository;
        this.issueRepository = issueRepository;
    }

    @QueryMapping
    public List<Project> projects() {
        return projectRepository.findAll();
    }

    @QueryMapping
    public Project project(@Argument Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id));
    }

    @BatchMapping(typeName = "Project", field = "issues")
    public Map<Project, List<Issue>> issues(List<Project> projects) {
        List<Long> projectIds = projects.stream()
                .map(Project::getId)
                .toList();

        Map<Long, List<Issue>> issuesByProjectId = issueRepository.findByProjectIdIn(projectIds).stream()
                .collect(Collectors.groupingBy(Issue::getProjectId));

        return projects.stream()
                .collect(Collectors.toMap(
                        project -> project,
                        project -> issuesByProjectId.getOrDefault(project.getId(), Collections.emptyList())
                ));
    }
}
