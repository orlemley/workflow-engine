-- I will be migrating to two separate schemas later, since this spring application logic really shouldn't be mixed with the engine logic

CREATE TABLE space_role_permissions (
    space_role TEXT,
    space_permission TEXT,

    CONSTRAINT pk_space_role_space_permission
        PRIMARY KEY (space_role, space_permission)
);

CREATE TABLE space_role_workflow_permissions (
    space_role TEXT,
    workflow_permission TEXT,

    CONSTRAINT pk_space_role_workflow_permission
        PRIMARY KEY (space_role, workflow_permission)
);

CREATE TABLE workflow_role_permissions (
    workflow_role TEXT,
    workflow_permission TEXT,

    CONSTRAINT pk_workflow_role_workflow_permission
        PRIMARY KEY (workflow_role, workflow_permission)
);

ALTER TABLE user_spaces (
    ADD CONSTRAINT fk_user_spaces_role
        FOREIGN KEY (role) REFERENCES spaces_role_permissions(space_role)
);

ALTER TABLE user_workflows (
    ADD CONSTRAINT fk_user_workflows_role
        FOREIGN KEY (role) REFERENCES workflow_role_permissions(workflow_role)
);

DROP INDEX user_workflows_one_owner;