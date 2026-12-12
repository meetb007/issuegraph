# GraphQL Basics — A Practical Guide (with Spring Boot & PostgreSQL)

This guide introduces **GraphQL** from first principles, explains *why* teams choose it over traditional REST APIs, and shows how it maps cleanly onto **Java Spring Boot** and **PostgreSQL**.

---

## 1. What Is GraphQL and Why Does It Exist?

**GraphQL** is a **query language for your API** and a **server-side runtime** for executing those queries using a strongly typed schema you define.

In a traditional REST API, the **server** decides what shape of data each endpoint returns. In GraphQL, the **client** asks for the exact fields and nested relationships it needs — nothing more, nothing less — from a single endpoint (usually `POST /graphql`).

### The 3 Classic REST Pain Points GraphQL Solves

| Pain Point | What Happens in REST | How GraphQL Fixes It |
| :--- | :--- | :--- |
| **Over-fetching** | `GET /issues/42` returns 25 fields (full markdown description, audit logs, metadata) even when a mobile Kanban card only needs `id`, `title`, and `status`. | Client queries `{ issue(id: 42) { id title status } }` and receives only those 3 fields. |
| **Under-fetching (Waterfalls)** | Rendering an issue detail view requires `GET /issues/42`, then `GET /users/7` (assignee), then `GET /issues/42/comments`, then `GET /users/...` for each comment author. | Client fetches `issue -> assignee -> comments -> author` in **one single HTTP request**. |
| **Endpoint Proliferation** | Teams end up maintaining `/issues/summary`, `/issues/detail`, `/issues/with-comments`, or `/v2/issues` to satisfy different UI screens. | One typed schema serves web, mobile, and admin clients without creating screen-specific endpoints. |

---

## 2. Core Building Blocks (Schema Definition Language — SDL)

Every GraphQL API starts with a **schema** written in SDL (`.graphqls` files in Spring Boot). The schema is a strict contract between client and server.

### Scalar Types
GraphQL has 5 built-in scalar types:
- `ID` — Unique identifier (serialized as a String)
- `String` — UTF-8 character sequence
- `Int` — Signed 32-bit integer
- `Float` — Signed double-precision floating-point value
- `Boolean` — `true` or `false`

### Object Types, Non-Null (`!`), and Lists (`[...]`)

```graphql
type User {
  id: ID!
  name: String!
  email: String!
  avatarUrl: String      # Nullable (no !)
}

type Issue {
  id: ID!
  title: String!
  status: IssueStatus!
  assignee: User         # Can be null if unassigned
  comments: [Comment!]!  # Non-null list of non-null Comment objects
}
```

> **Tip on `[Comment!]!`:**
> - `[Comment]` = list can be `null`, items can be `null`
> - `[Comment!]` = list can be `null`, items cannot be `null`
> - `[Comment!]!` = list cannot be `null` (at worst `[]`), items cannot be `null` (best practice!)

### Enums and Input Types

```graphql
enum IssueStatus {
  TODO
  IN_PROGRESS
  IN_REVIEW
  DONE
}

input CreateIssueInput {
  projectId: ID!
  title: String!
  description: String
  priority: Priority = MEDIUM   # Default value
  assigneeId: ID
}
```

> **Why `input` instead of `type`?**
> `type` is for **output** (responses, which can have nested resolvers and circular references). `input` is strictly for **arguments** passed into Queries and Mutations.

---

## 3. Operations: Query, Mutation, and Subscription

GraphQL has three root operation types:

### 1. `Query` (Read Data — like `GET`)
```graphql
type Query {
  projects: [Project!]!
  issue(id: ID!): Issue
  issues(filter: IssueFilterInput): [Issue!]!
}
```

### 2. `Mutation` (Write Data — like `POST` / `PUT` / `PATCH` / `DELETE`)
```graphql
type Mutation {
  createIssue(input: CreateIssueInput!): Issue!
  updateIssueStatus(id: ID!, status: IssueStatus!): Issue!
  addComment(input: AddCommentInput!): Comment!
}
```
Notice that mutations **also return an object** (e.g., `Issue!`), so the client can immediately request the updated fields without making a second follow-up read request.

### 3. `Subscription` (Real-Time Updates — like WebSockets / SSE)
Used for live event streams (e.g., `issueUpdated(projectId: ID!): Issue!`). For most CRUD + dashboard APIs, `Query` and `Mutation` are all you need.

---

## 4. Client Query Mechanics

### Variables (Never Concatenate User Input into Query Strings)
```graphql
query GetIssueDetails($issueId: ID!) {
  issue(id: $issueId) {
    id
    title
    status
    assignee {
      name
    }
    comments {
      body
      author {
        name
      }
    }
  }
}
```
Variables JSON sent alongside the query:
```json
{
  "issueId": "101"
}
```

### Aliases (Querying the Same Field Twice with Different Arguments)
```graphql
query BoardColumns($projectId: ID!) {
  todo: issues(filter: { projectId: $projectId, status: TODO }) {
    id
    title
  }
  inProgress: issues(filter: { projectId: $projectId, status: IN_PROGRESS }) {
    id
    title
  }
}
```

### Fragments (Reusable Field Sets)
```graphql
fragment IssueCard on Issue {
  id
  title
  status
  priority
}

query ProjectBoard($id: ID!) {
  project(id: $id) {
    name
    issues {
      ...IssueCard
    }
  }
}
```

### Introspection & GraphiQL
GraphQL schemas are self-documenting. Tools like **GraphiQL** (built into Spring for GraphQL at `/graphiql`) query the schema's `__schema` metadata to give you autocomplete, inline documentation, and instant query testing in the browser.

---

## 5. How GraphQL Works in Spring Boot + PostgreSQL

Spring Boot's official **`spring-boot-starter-graphql`** uses a **schema-first** approach:
1. You write `src/main/resources/graphql/schema.graphqls`.
2. You annotate `@Controller` methods to bind Java methods to GraphQL fields.

### Core Annotations

| Annotation | Purpose | Example |
| :--- | :--- | :--- |
| `@QueryMapping` | Maps a method to a field on `type Query` | `@QueryMapping public Issue issue(@Argument Long id)` |
| `@MutationMapping` | Maps a method to a field on `type Mutation` | `@MutationMapping public Issue createIssue(@Argument CreateIssueInput input)` |
| `@SchemaMapping` | Resolves a nested field on a specific GraphQL type | `@SchemaMapping(typeName = "Issue", field = "comments")` |
| `@BatchMapping` | Batches nested field resolution across parent objects | `@BatchMapping(typeName = "Issue", field = "assignee")` |

### The #1 Pitfall in GraphQL + SQL: The N+1 Problem

Suppose you run:
```graphql
query {
  issues {
    id
    title
    assignee {
      name
    }
  }
}
```
If you use a naive `@SchemaMapping` for `assignee`:
1. Spring executes **1 SQL query** to fetch 20 issues (`SELECT * FROM issues`).
2. Then for *each* of the 20 issues, it executes **1 SQL query** (`SELECT * FROM users WHERE id = ?`).
3. Total: **1 + 20 = 21 SQL queries**!

#### The Fix: `@BatchMapping` (DataLoader Pattern)
Spring for GraphQL's `@BatchMapping` collects all `Issue` objects first, extracts their `assigneeId`s, and calls your method **once** with the whole `List<Issue>`:

```java
@BatchMapping(typeName = "Issue", field = "assignee")
public Map<Issue, User> assignee(List<Issue> issues) {
    // 1. Collect distinct user IDs from all issues
    // 2. Run ONE SQL query: SELECT * FROM users WHERE id IN (...)
    // 3. Return Map<Issue, User>
}
```
Result: **2 SQL queries total** regardless of whether you fetched 20 issues or 500 issues.

### Error Handling
Because GraphQL always returns HTTP `200 OK` for valid GraphQL requests (with an `"errors"` array in the JSON payload), Spring for GraphQL lets you extend `DataFetcherExceptionResolverAdapter` to map domain exceptions (like `ResourceNotFoundException`) to clean GraphQL errors with `ErrorType.NOT_FOUND` or `ErrorType.BAD_REQUEST`.

---

## 6. When to Use GraphQL vs. REST

| Scenario | Better Choice | Why |
| :--- | :--- | :--- |
| Relational data with nested views (dashboards, feeds, issue trackers) | **GraphQL** | One request, exact fields, no endpoint explosion |
| Multiple clients (mobile, web, partner API) needing different payload sizes | **GraphQL** | Clients control field selection |
| Simple CRUD microservice or public webhook receiver | **REST** | Less boilerplate, universal HTTP semantics |
| Binary file uploads/downloads or heavy CDN HTTP caching (`ETag` / `GET` URLs) | **REST** | HTTP caching and multipart streams work natively |

> **Rule of thumb:** GraphQL and REST are not mutually exclusive. Many teams run GraphQL as the **client-facing API layer** while keeping REST or gRPC for internal service-to-service communication and file uploads.
