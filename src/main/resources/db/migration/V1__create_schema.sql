CREATE TABLE users (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    owner_id UUID NOT NULL,
    CONSTRAINT fk_projects_owner
        FOREIGN KEY (owner_id)
        REFERENCES users (id)
);

CREATE TABLE tasks (
    id UUID PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    status VARCHAR(255) NOT NULL,
    project_id UUID NOT NULL,
    assignee_id UUID,
    version BIGINT NOT NULL,
    CONSTRAINT fk_tasks_project
        FOREIGN KEY (project_id)
        REFERENCES projects (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_tasks_assignee
        FOREIGN KEY (assignee_id)
        REFERENCES users (id)
);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    event_type VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP(6) WITH TIME ZONE
);

CREATE INDEX idx_projects_owner_id
    ON projects (owner_id);

CREATE INDEX idx_tasks_project_id
    ON tasks (project_id);

CREATE INDEX idx_tasks_assignee_id
    ON tasks (assignee_id);

CREATE INDEX idx_tasks_status
    ON tasks (status);

CREATE INDEX idx_tasks_project_id_status_title
    ON tasks (project_id, status, title);

CREATE INDEX idx_outbox_events_pending_created_at_id
    ON outbox_events (created_at ASC, id ASC)
    WHERE processed_at IS NULL;

CREATE INDEX idx_outbox_events_task_assigned_task_id
    ON outbox_events ((payload ->> 'taskId'))
    WHERE event_type = 'TASK_ASSIGNED';
