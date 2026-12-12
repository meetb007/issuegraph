# IssueGraph — GraphQL Project Plan (Spring Boot + PostgreSQL)

**IssueGraph** is a lightweight SaaS Issue & Project Tracker (similar to Linear or Jira) built with **Java 21**, **Spring Boot (`spring-boot-starter-graphql`)**, **Maven**, and **PostgreSQL**.

New to GraphQL? Start with [GRAPHQL_BASICS.md](./GRAPHQL_BASICS.md) before diving into the milestones below.

---

## Why GraphQL Over REST for This Use Case

An issue tracker is a textbook real-world case where traditional REST APIs struggle:

| Screen / Client Need | REST Approach | GraphQL (`POST /graphql`) |
| :--- | :--- | :--- |
| **Kanban Board View** | `GET /projects/1/issues` returns bloated issue objects (descriptions, metadata) or requires a custom `/issues/summary` endpoint. | Client requests only `{ id title status priority assignee { name avatarUrl } }`. |
| **Issue Detail Modal** | Waterfall of 4+ calls: `GET /issues/10`, `GET /users/2`, `GET /issues/10/comments`, `GET /users/...` for each comment author. | **Single request** fetching `issue -> reporter, assignee, comments -> author`. |
| **Multi-Column Board Load** | 3 separate `GET /issues?status=...` calls from the frontend. | **One request using aliases** (`todo: issues(...)`, `inProgress: issues(...)`, `done: issues(...)`). |
| **Filtered Search** | Combinatorial query params or custom search endpoints. | Typed `IssueFilterInput` (`projectId`, `status`, `priority`, `assigneeId`). |

---

## Architecture & Database Schema

```mermaid
flowchart LR
    Client["Client / GraphiQL"] -->|"POST /graphql"| GQL["Spring for GraphQL"]
    GQL -->|"@QueryMapping / @MutationMapping"| Ctrl["GraphQL Controllers"]
    Ctrl -->|"@BatchMapping (DataLoader)"| Repo["Spring Data JPA"]
    Repo -->|"Batched SQL (IN clauses)"| PG[("PostgreSQL")]
```

### PostgreSQL ER Diagram

```mermaid
erDiagram
    PROJECTS ||--o{ ISSUES : contains
    USERS ||--o{ ISSUES : "reported_by"
    USERS ||--o{ ISSUES : "assigned_to"
    ISSUES ||--o{ COMMENTS : has
    USERS ||--o{ COMMENTS : writes

    PROJECTS {
        bigint id PK
        varchar key UK
        varchar name
        text description
        timestamp created_at
    }
    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar avatar_url
        timestamp created_at
    }
    ISSUES {
        bigint id PK
        bigint project_id FK
        bigint reporter_id FK
        bigint assignee_id FK
        varchar title
        text description
        varchar status
        varchar priority
        timestamp created_at
        timestamp updated_at
    }
    COMMENTS {
        bigint id PK
        bigint issue_id FK
        bigint author_id FK
        text body
        timestamp created_at
    }
```

---

## Implementation Milestones

### Milestone 1 — Project Bootstrap & PostgreSQL Data Layer
**Goal:** Running Spring Boot app connected to PostgreSQL with schema + seed data.
- [ ] Initialize Maven project (`pom.xml`) with `spring-boot-starter-web`, `spring-boot-starter-graphql`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `flyway-core`, `flyway-database-postgresql`, `postgresql`, and `spring-graphql-test`.
- [ ] Configure `application.yml` (datasource, Flyway, `spring.graphql.graphiql.enabled=true`, and Hibernate SQL logging to observe queries).
- [ ] Create Flyway migrations:
  - `V1__init_schema.sql` (`users`, `projects`, `issues`, `comments` with indexes on foreign keys).
  - `V2__seed_data.sql` (sample users, 2 projects, 8–10 issues across statuses, and comments).
- [ ] Implement JPA entities (`User`, `Project`, `Issue`, `Comment`) and Spring Data JPA repositories.

### Milestone 2 — GraphQL Schema (`schema.graphqls`) & Read Queries
**Goal:** Core GraphQL contract and top-level queries working in GraphiQL.
- [ ] Author `src/main/resources/graphql/schema.graphqls`:
  - Types: `User`, `Project`, `Issue`, `Comment`
  - Enums: `IssueStatus` (`TODO`, `IN_PROGRESS`, `IN_REVIEW`, `DONE`), `Priority` (`LOW`, `MEDIUM`, `HIGH`, `URGENT`)
  - Inputs: `IssueFilterInput`, `CreateIssueInput`, `UpdateIssueInput`, `AddCommentInput`
- [ ] Implement `ProjectController` and `IssueController` with `@QueryMapping`:
  - `projects`, `project(id)`
  - `issue(id)`, `issues(filter)` (supporting optional `projectId`, `status`, `priority`, `assigneeId`)
- [ ] Test queries in GraphiQL (`/graphiql`).

### Milestone 3 — Nested Resolvers & Mutations
**Goal:** Deep graph traversal and validated write operations.
- [ ] Add `@SchemaMapping` resolvers for nested fields (`Issue.project`, `Issue.reporter`, `Issue.assignee`, `Issue.comments`, `Comment.author`, `Project.issues`).
- [ ] Implement `@MutationMapping` operations:
  - `createIssue(input)`
  - `updateIssueStatus(id, status)`
  - `assignIssue(issueId, assigneeId)`
  - `addComment(input)`
- [ ] Add `jakarta.validation` constraints on input DTOs (e.g., `@NotBlank` title/comment body).

### Milestone 4 — Solving N+1 Queries (`@BatchMapping`) & Error Handling
**Goal:** Production-grade SQL efficiency and clean GraphQL error responses.
- [ ] Query `issues { title assignee { name } comments { body author { name } } }` and inspect Hibernate SQL logs to observe the N+1 query problem.
- [ ] Refactor nested resolvers (`Issue.assignee`, `Issue.reporter`, `Issue.comments`, `Comment.author`) to `@BatchMapping` using `findByIdIn` / `findByIssueIdIn` repository methods.
- [ ] Verify in SQL logs that N+1 queries collapse into batched `WHERE id IN (...)` queries.
- [ ] Implement `GraphQlExceptionResolver` (`DataFetcherExceptionResolverAdapter`) to return structured `NOT_FOUND` and `BAD_REQUEST` GraphQL errors.

### Milestone 5 — Testing & Verification
**Goal:** Automated GraphQL test suite and end-to-end verification.
- [ ] Write `@GraphQlTest` / `HttpGraphQlTester` tests covering:
  - Fetching filtered issues and nested `assignee` / `comments`
  - Creating an issue and adding a comment via mutations
  - Handling missing IDs (`NOT_FOUND`) and invalid inputs (`BAD_REQUEST`)
- [ ] Run `./mvnw test` and confirm all tests pass.
- [ ] Compare a multi-screen GraphQL query against the equivalent REST calls in GraphiQL.

---

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot 3.x + Spring for GraphQL
- **Build Tool:** Maven
- **Database:** PostgreSQL + Flyway Migrations
- **Testing:** JUnit 5 + `GraphQlTester`

---

## Running the Project

### Prerequisites
- Java 21+
- Maven 3.9+ (or use `./mvnw`)
- Running PostgreSQL instance with a database named `issuegraph`

### Configuration
Set database credentials via environment variables or `src/main/resources/application.yml`:
```yaml
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/issuegraph
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=postgres
```

### Start & Test
```bash
# Run the application
./mvnw spring-boot:run

# Run automated tests
./mvnw test
```
Once running, open **GraphiQL** at `http://localhost:8080/graphiql`.

---

## Sample GraphQL Operations to Try

### 1. Single-Request Issue Detail (Replaces 4+ REST Calls)
```graphql
query GetIssueDetail($id: ID!) {
  issue(id: $id) {
    id
    title
    description
    status
    priority
    project {
      key
      name
    }
    reporter {
      name
    }
    assignee {
      name
      avatarUrl
    }
    comments {
      id
      body
      createdAt
      author {
        name
      }
    }
  }
}
```

### 2. Multi-Column Kanban Board in One Request (Using Aliases)
```graphql
query KanbanBoard($projectId: ID!) {
  todo: issues(filter: { projectId: $projectId, status: TODO }) {
    id
    title
    priority
    assignee { name }
  }
  inProgress: issues(filter: { projectId: $projectId, status: IN_PROGRESS }) {
    id
    title
    priority
    assignee { name }
  }
  done: issues(filter: { projectId: $projectId, status: DONE }) {
    id
    title
    priority
    assignee { name }
  }
}
```

### 3. Create Issue Mutation
```graphql
mutation CreateNewIssue {
  createIssue(input: {
    projectId: "1"
    reporterId: "1"
    assigneeId: "2"
    title: "Optimize GraphQL batch loading for comments"
    description: "Ensure Comment.author uses @BatchMapping to avoid N+1 SQL queries."
    priority: HIGH
  }) {
    id
    title
    status
    assignee {
      name
    }
  }
}
```
