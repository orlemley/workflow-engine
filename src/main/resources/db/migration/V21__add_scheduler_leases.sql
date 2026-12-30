ALTER TABLE workflow_runs
ADD COLUMN scheduler_id VARCHAR(255),
ADD COLUMN scheduler_lease_expiration_time TIMESTAMPTZ,
ADD COLUMN scheduler_lease_round BIGINT NOT NULL DEFAULT 0;

ALTER TABLE workflow_runs
ADD CONSTRAINT workflow_run_scheduler_lease_consistency
CHECK ((scheduler_id IS NULL) = (scheduler_lease_expiration_time IS NULL));

CREATE INDEX workflow_runs_scheduler_id_index
    ON workflow_runs (scheduler_id)
    WHERE workflow_run_status IN ('CREATED', 'RUNNING');

CREATE INDEX workflow_runs_scheduler_expiration_time_index
    ON workflow_runs (scheduler_lease_expiration_time)
    WHERE workflow_run_status IN ('CREATED', 'RUNNING');