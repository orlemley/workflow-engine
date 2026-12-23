ALTER TABLE users
ADD COLUMN user_name TEXT NOT NULL;

ALTER TABLE users
ADD COLUMN default_space_id TEXT NOT NULL;

ALTER TABLE users
ADD CONSTRAINT fk_users_default_space_id
    FOREIGN KEY (default_space_id) REFERENCES spaces (space_id);