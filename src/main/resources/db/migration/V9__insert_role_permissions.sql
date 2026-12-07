ALTER TABLE user_workflows
DROP CONSTRAINT role_names;

ALTER TABLE user_spaces
DROP CONSTRAINT role_names;

INSERT INTO space_role_permissions (space_role, space_permission)
VALUES
    ('MEMBER', 'READ'),

    ('ADMIN', 'READ'),
    ('ADMIN', 'EDIT'),
    ('ADMIN', 'CREATE_WORKFLOW'),
    ('ADMIN', 'MANAGE_PERMISSIONS'),

    ('OWNER', 'READ'),
    ('OWNER', 'EDIT'),
    ('OWNER', 'CREATE_WORKFLOW'),
    ('OWNER', 'MANAGE_PERMISSIONS'),
    ('OWNER', 'DELETE'),
    ('OWNER', 'TRANSFER_OWNERSHIP');

INSERT INTO space_role_workflow_permissions (space_role, workflow_permission)
VALUES
    ('ADMIN', 'READ'),
    ('ADMIN', 'READ_RUNS'),
    ('ADMIN', 'EXECUTE'),
    ('ADMIN', 'CANCEL_RUNS'),
    ('ADMIN', 'EDIT'),
    ('ADMIN', 'COMPILE'),
    ('ADMIN', 'DELETE'),
    ('ADMIN', 'MANAGE_PERMISSIONS'),

    ('OWNER', 'READ'),
    ('OWNER', 'READ_RUNS'),
    ('OWNER', 'EXECUTE'),
    ('OWNER', 'CANCEL_RUNS'),
    ('OWNER', 'EDIT'),
    ('OWNER', 'COMPILE'),
    ('OWNER', 'DELETE'),
    ('OWNER', 'MANAGE_PERMISSIONS');

INSERT INTO workflow_role_permissions (workflow_role, workflow_permission)
VALUES
    ('VIEWER', 'READ'),

    ('OPERATOR', 'READ'),
    ('OPERATOR', 'READ_RUNS'),
    ('OPERATOR', 'EXECUTE'),
    ('OPERATOR', 'CANCEL_RUNS'),

    ('EDITOR', 'READ'),
    ('EDITOR', 'EDIT'),
    ('EDITOR', 'COMPILE'),

    ('ADMIN', 'READ'),
    ('ADMIN', 'READ_RUNS'),
    ('ADMIN', 'EXECUTE'),
    ('ADMIN', 'CANCEL_RUNS'),
    ('ADMIN', 'EDIT'),
    ('ADMIN', 'COMPILE'),
    ('ADMIN', 'DELETE'),
    ('ADMIN', 'MANAGE_PERMISSIONS');