ALTER TABLE task_runs
    ADD COLUMN failed_execution_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN lease_recovery_count INTEGER NOT NULL DEFAULT 0,

    ADD CONSTRAINT task_run_failed_execution_count_greater_equal_zero
        CHECK (failed_execution_count >= 0),

    ADD CONSTRAINT task_run_lease_recovery_count_greater_equal_zero
        CHECK (lease_recovery_count >= 0);