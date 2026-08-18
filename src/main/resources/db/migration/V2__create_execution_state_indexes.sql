CREATE INDEX compiled_workflows_by_workflow_id_index
    ON compiled_workflows (workflow_id);

CREATE INDEX task_runs_status_index
    ON task_runs (workflow_run_id, task_run_status);

CREATE INDEX task_runs_retry_wait_index
    ON task_runs (workflow_run_id, task_run_status, next_attempt_time);

CREATE INDEX task_runs_successor_processing_index
    ON task_runs (workflow_run_id, successor_processing_status);

CREATE INDEX task_runs_successor_processing_lease_expiration_index
    ON task_runs (workflow_run_id,successor_processing_status,successor_processing_lease_expiration_time);

CREATE INDEX task_attempts_by_task_run_index
    ON task_attempts (workflow_run_id,task_id,attempt_number);

CREATE INDEX task_attempts_lease_expiration_index
    ON task_attempts (workflow_run_id, task_attempt_status, lease_expiration_time);