CREATE TABLE workflow_definitions (
      workflow_id VARCHAR PRIMARY KEY,
      name VARCHAR NOT NULL,
      version BIGINT NOT NULL,
      creation_time TIMESTAMPTZ NOT NULL,
      update_time TIMESTAMPTZ NOT NULL,
      workflow_definition JSONB NOT NULL,
      workflow_layout JSONB NOT NULL
);