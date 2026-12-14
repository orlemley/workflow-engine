ALTER TABLE user_workflows
DROP CONSTRAINT pk_user_id_workflow_id;

ALTER TABLE user_workflows
ADD CONSTRAINT pk_user_id_workflow_id_role
    PRIMARY KEY (user_id, workflow_id, role);

ALTER TABLE user_spaces
DROP CONSTRAINT pk_user_id_space_id;

ALTER TABLE user_spaces
ADD CONSTRAINT pk_user_id_space_id_role
    PRIMARY KEY (user_id, space_id, role);