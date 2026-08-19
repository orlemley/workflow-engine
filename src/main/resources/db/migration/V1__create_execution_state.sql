CREATE TABLE compiled_workflows (
    compiled_workflow_id UUID PRIMARY KEY,
    workflow_id VARCHAR(255) NOT NULL,
    compiled_workflow_hash VARCHAR(255) NOT NULL,
    compiled_workflow JSONB NOT NULL,
    creation_time TIMESTAMPTZ NOT NULL,

    CONSTRAINT unique_compiled_workflow_hash
        UNIQUE (workflow_id, compiled_workflow_hash)
);

CREATE TABLE workflow_runs (
    workflow_run_id UUID PRIMARY KEY,
    compiled_workflow_id UUID NOT NULL,
    creation_time TIMESTAMPTZ NOT NULL,
    workflow_run_status VARCHAR(32) NOT NULL,
    start_time TIMESTAMPTZ,
    completion_time TIMESTAMPTZ,
    cancellation_reason TEXT,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_workflow_runs_compiled_workflow_id
        FOREIGN KEY (compiled_workflow_id) REFERENCES compiled_workflows(compiled_workflow_id),

    CONSTRAINT workflow_run_version_greater_equal_zero
       CHECK (version >= 0)
);

CREATE TABLE task_runs (
    workflow_run_id UUID NOT NULL,
    task_id VARCHAR(255) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    creation_time TIMESTAMPTZ NOT NULL,
    task_run_status VARCHAR(32) NOT NULL,
    successor_processing_status VARCHAR(32) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    resolved_input JSONB,
    output JSONB,
    last_failure JSONB,
    scheduler_id VARCHAR(255),
    successor_processing_lease_expiration_time TIMESTAMPTZ,
    next_attempt_time TIMESTAMPTZ,
    ready_time TIMESTAMPTZ,
    start_time TIMESTAMPTZ,
    completion_time TIMESTAMPTZ,
    skip_reason TEXT,
    cancellation_reason TEXT,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_task_runs
       PRIMARY KEY (workflow_run_id, task_id),

    CONSTRAINT fk_task_runs_workflow_run_id
       FOREIGN KEY (workflow_run_id) REFERENCES workflow_runs(workflow_run_id),

    CONSTRAINT task_run_attempt_count_greater_equal_zero
       CHECK (attempt_count >= 0),

    CONSTRAINT task_run_version_greater_equal_zero
       CHECK (version >= 0)
);

CREATE TABLE task_attempts (
    attempt_id UUID PRIMARY KEY,
    workflow_run_id UUID NOT NULL,
    task_id VARCHAR(255) NOT NULL,
    attempt_number INTEGER NOT NULL,
    start_time TIMESTAMPTZ,
    task_attempt_status VARCHAR(32) NOT NULL,
    completion_time TIMESTAMPTZ,
    output JSONB,
    task_failure JSONB,
    cancellation_reason TEXT,
    worker_id VARCHAR(255),
    lease_expiration_time TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_task_attempts_task_run_key
        FOREIGN KEY (workflow_run_id, task_id) REFERENCES task_runs(workflow_run_id, task_id),

    CONSTRAINT unique_task_attempt_number
        UNIQUE (workflow_run_id, task_id, attempt_number),

    CONSTRAINT task_attempt_number_greater_equal_one
        CHECK (attempt_number >= 1),

    CONSTRAINT task_attempt_version_greater_equal_zero
        CHECK (version >= 0)
);