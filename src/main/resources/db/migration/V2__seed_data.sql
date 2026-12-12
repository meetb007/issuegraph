INSERT INTO users (name, email, avatar_url) VALUES
    ('Alice Chen', 'alice@example.com', 'https://avatars.example.com/alice.png'),
    ('Bob Martinez', 'bob@example.com', 'https://avatars.example.com/bob.png'),
    ('Carol Patel', 'carol@example.com', 'https://avatars.example.com/carol.png');

INSERT INTO projects (key, name, description) VALUES
    ('CORE', 'Core Platform', 'Core backend services and GraphQL API'),
    ('WEB', 'Web Dashboard', 'Frontend issue tracking dashboard');

INSERT INTO issues (project_id, reporter_id, assignee_id, title, description, status, priority) VALUES
    (1, 1, 2, 'Set up GraphQL schema and DataLoader', 'Define base GraphQL types and configure batch loading for N+1 prevention.', 'DONE', 'HIGH'),
    (1, 2, 1, 'Add Flyway database migrations', 'Create initial schema and seed data migrations for PostgreSQL.', 'IN_REVIEW', 'HIGH'),
    (1, 1, 3, 'Implement issue filtering query', 'Support filtering issues by project, status, priority, and assignee.', 'IN_PROGRESS', 'MEDIUM'),
    (1, 3, NULL, 'Add rate limiting to GraphQL endpoint', 'Protect public GraphQL queries from excessive request rates.', 'TODO', 'LOW'),
    (2, 2, 2, 'Build issue board Kanban view', 'Display issues grouped by status columns with drag-and-drop.', 'IN_PROGRESS', 'URGENT'),
    (2, 3, 1, 'Fix pagination on project list', 'Project list truncates after 10 items without next-page controls.', 'TODO', 'MEDIUM');

INSERT INTO comments (issue_id, author_id, body) VALUES
    (1, 2, 'DataLoader configuration is verified and ready for review.'),
    (2, 1, 'Migration scripts tested cleanly against PostgreSQL 16.'),
    (3, 3, 'Working on the JPA Specification predicate builder now.'),
    (5, 1, 'Prioritizing this for the upcoming sprint demo.');
