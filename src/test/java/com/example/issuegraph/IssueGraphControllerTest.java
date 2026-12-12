package com.example.issuegraph;

import com.example.issuegraph.controller.CommentController;
import com.example.issuegraph.controller.IssueController;
import com.example.issuegraph.controller.ProjectController;
import com.example.issuegraph.exception.GraphQlExceptionResolver;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@GraphQlTest({ProjectController.class, IssueController.class, CommentController.class})
@Import(GraphQlExceptionResolver.class)
class IssueGraphControllerTest {

    @Autowired
    private GraphQlTester graphQlTester;

    @MockitoBean
    private ProjectRepository projectRepository;

    @MockitoBean
    private IssueRepository issueRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private CommentRepository commentRepository;

    @Test
    void projectsQueryReturnsAllProjects() {
        Project project = new Project();
        project.setId(1L);
        project.setKey("IG");
        project.setName("IssueGraph");

        when(projectRepository.findAll()).thenReturn(List.of(project));

        graphQlTester.document("""
                query {
                    projects {
                        id
                        key
                        name
                    }
                }
                """)
                .execute()
                .path("projects[0].id").entity(String.class).isEqualTo("1")
                .path("projects[0].key").entity(String.class).isEqualTo("IG")
                .path("projects[0].name").entity(String.class).isEqualTo("IssueGraph");
    }

    @Test
    void issueQueryReturnsNestedAssigneeAndComments() {
        Project project = new Project();
        project.setId(1L);
        project.setKey("IG");
        project.setName("IssueGraph");

        User assignee = new User();
        assignee.setId(2L);
        assignee.setName("Alice");
        assignee.setEmail("alice@example.com");

        Issue issue = new Issue();
        issue.setId(10L);
        issue.setTitle("Fix GraphQL N+1");
        issue.setStatus(IssueStatus.TODO);
        issue.setPriority(Priority.HIGH);
        issue.setProjectId(project.getId());
        issue.setAssigneeId(assignee.getId());

        Comment comment = new Comment();
        comment.setId(100L);
        comment.setBody("BatchMapping resolves this");
        comment.setIssueId(issue.getId());
        comment.setAuthorId(assignee.getId());

        when(issueRepository.findById(10L)).thenReturn(Optional.of(issue));
        when(userRepository.findAllById(any())).thenReturn(List.of(assignee));
        when(commentRepository.findByIssueIdIn(List.of(10L))).thenReturn(List.of(comment));

        graphQlTester.document("""
                query {
                    issue(id: 10) {
                        id
                        title
                        assignee {
                            id
                            name
                        }
                        comments {
                            id
                            body
                        }
                    }
                }
                """)
                .execute()
                .path("issue.id").entity(String.class).isEqualTo("10")
                .path("issue.title").entity(String.class).isEqualTo("Fix GraphQL N+1")
                .path("issue.assignee.name").entity(String.class).isEqualTo("Alice")
                .path("issue.comments[0].body").entity(String.class).isEqualTo("BatchMapping resolves this");
    }

    @Test
    void issueQueryNotFoundReturnsNotFoundError() {
        when(issueRepository.findById(999L)).thenReturn(Optional.empty());

        graphQlTester.document("""
                query {
                    issue(id: 999) {
                        id
                        title
                    }
                }
                """)
                .execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.NOT_FOUND);
    }

    @Test
    void createIssueMutationCreatesAndReturnsIssue() {
        Project project = new Project();
        project.setId(1L);
        project.setKey("IG");
        project.setName("IssueGraph");

        User reporter = new User();
        reporter.setId(2L);
        reporter.setName("Bob");
        reporter.setEmail("bob@example.com");

        Issue saved = new Issue();
        saved.setId(42L);
        saved.setTitle("New issue");
        saved.setDescription("Details");
        saved.setStatus(IssueStatus.TODO);
        saved.setPriority(Priority.HIGH);
        saved.setProjectId(project.getId());
        saved.setReporterId(reporter.getId());

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(userRepository.findById(2L)).thenReturn(Optional.of(reporter));
        when(issueRepository.save(any(Issue.class))).thenReturn(saved);

        graphQlTester.document("""
                mutation {
                    createIssue(input: {
                        projectId: 1
                        reporterId: 2
                        title: "New issue"
                        description: "Details"
                        priority: HIGH
                    }) {
                        id
                        title
                        status
                        priority
                    }
                }
                """)
                .execute()
                .path("createIssue.id").entity(String.class).isEqualTo("42")
                .path("createIssue.title").entity(String.class).isEqualTo("New issue")
                .path("createIssue.status").entity(IssueStatus.class).isEqualTo(IssueStatus.TODO)
                .path("createIssue.priority").entity(Priority.class).isEqualTo(Priority.HIGH);
    }
}
