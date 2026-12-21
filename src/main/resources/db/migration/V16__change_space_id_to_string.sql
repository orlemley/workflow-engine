ALTER TABLE spaces
ALTER COLUMN space_id TYPE TEXT;

ALTER TABLE user_spaces
ALTER COLUMN space_id TYPE TEXT;

ALTER TABLE workflow_definitions
ALTER COLUMN space_id TYPE TEXT;