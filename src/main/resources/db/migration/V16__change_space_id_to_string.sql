DROP VIEW effective_workflow_permissions;

ALTER TABLE user_spaces
DROP CONSTRAINT fk_user_spaces_space_id;

ALTER TABLE workflow_definitions
DROP CONSTRAINT fk_workflow_definitions_space_id;

ALTER TABLE spaces
ALTER COLUMN space_id TYPE TEXT;

ALTER TABLE user_spaces
ALTER COLUMN space_id TYPE TEXT;

ALTER TABLE workflow_definitions
ALTER COLUMN space_id TYPE TEXT;

ALTER TABLE user_spaces
ADD CONSTRAINT fk_user_spaces_space_id
    FOREIGN KEY (space_id) REFERENCES spaces(space_id) ON DELETE CASCADE;

ALTER TABLE workflow_definitions
ADD CONSTRAINT fk_workflow_definitions_space_id
    FOREIGN KEY (space_id) REFERENCES spaces(space_id);

CREATE VIEW effective_workflow_permissions AS
SELECT uw.user_id, uw.workflow_id, wp.workflow_permission
FROM user_workflows uw
         INNER JOIN workflow_role_permissions wp
                    ON uw.role=wp.workflow_role

UNION

SELECT us.user_id, w.workflow_id, swp.workflow_permission
FROM user_spaces us
         INNER JOIN space_role_workflow_permissions swp
                    ON us.role=swp.space_role
         INNER JOIN workflow_definitions w
                    ON us.space_id=w.space_id;