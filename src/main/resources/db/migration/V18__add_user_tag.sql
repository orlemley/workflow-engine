ALTER TABLE users
ADD COLUMN user_tag TEXT NOT NULL;

ALTER TABLE users
ADD CONSTRAINT unique_user_tag
    UNIQUE(user_tag);