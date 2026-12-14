ALTER TABLE user_workflows
DROP CONSTRAINT fk_user_workflows_user_id;

ALTER TABLE user_workflows
ADD CONSTRAINT fk_user_workflows_user_id
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE;

ALTER TABLE user_workflows
DROP CONSTRAINT fk_user_workflows_workflow_id;

ALTER TABLE user_workflows
ADD CONSTRAINT fk_user_workflows_workflow_id
    FOREIGN KEY (workflow_id) REFERENCES workflow_definitions(workflow_id) ON DELETE CASCADE;

ALTER TABLE user_spaces
DROP CONSTRAINT fk_user_spaces_user_id;

ALTER TABLE user_spaces
ADD CONSTRAINT fk_user_spaces_user_id
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE;

ALTER TABLE user_spaces
DROP CONSTRAINT fk_user_spaces_space_id;

ALTER TABLE user_spaces
ADD CONSTRAINT fk_user_spaces_space_id
    FOREIGN KEY (space_id) REFERENCES spaces(space_id) ON DELETE CASCADE;