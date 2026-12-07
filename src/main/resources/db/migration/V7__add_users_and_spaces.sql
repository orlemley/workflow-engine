CREATE TABLE users (
    user_id UUID PRIMARY KEY,
    issuer TEXT NOT NULL,
    subject TEXT NOT NULL,

    CONSTRAINT unique_issuer_subject
        UNIQUE(issuer, subject)
);

CREATE TABLE spaces (
    space_id UUID PRIMARY KEY,
    space_name VARCHAR(64) NOT NULL
);

CREATE TABLE user_workflows (
    user_id UUID,
    workflow_id VARCHAR,
    role TEXT NOT NULL,

    CONSTRAINT pk_user_id_workflow_id
        PRIMARY KEY (user_id, workflow_id),

    CONSTRAINT fk_user_workflows_user_id
        FOREIGN KEY (user_id) REFERENCES users(user_id),

    CONSTRAINT fk_user_workflows_workflow_id
        FOREIGN KEY (workflow_id) REFERENCES workflow_definitions(workflow_id),

    CONSTRAINT role_names
        CHECK (role IN ('owner', 'editor', 'viewer'))
);

CREATE TABLE user_spaces (
    user_id UUID,
    space_id UUID,
    role TEXT NOT NULL,

    CONSTRAINT pk_user_id_space_id
        PRIMARY KEY (user_id, space_id),

    CONSTRAINT fk_user_spaces_user_id
        FOREIGN KEY (user_id) REFERENCES users(user_id),

    CONSTRAINT fk_user_spaces_space_id
        FOREIGN KEY (space_id) REFERENCES spaces(space_id),

    CONSTRAINT role_names
        CHECK (role IN ('owner', 'editor', 'viewer'))
);

CREATE UNIQUE INDEX user_workflows_one_owner
ON user_workflows (workflow_id)
WHERE role = 'owner';

CREATE UNIQUE INDEX user_spaces_one_owner
ON user_spaces (space_id)
WHERE role = 'owner';