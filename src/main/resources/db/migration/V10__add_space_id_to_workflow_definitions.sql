ALTER TABLE workflow_definitions
ADD COLUMN space_id UUID;

ALTER TABLE workflow_definitions
ADD CONSTRAINT fk_workflow_definitions_space_id
    FOREIGN KEY (space_id) REFERENCES spaces(space_id);