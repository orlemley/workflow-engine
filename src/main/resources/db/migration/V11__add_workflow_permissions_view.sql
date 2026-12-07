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