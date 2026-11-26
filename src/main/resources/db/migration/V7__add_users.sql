CREATE TABLE users (
    user_id UUID PRIMARY KEY,
    issuer TEXT NOT NULL,
    subject TEXT NOT NULL,

    CONSTRAINT unique_issuer_subject
        UNIQUE(issuer, subject)
);