export type TaskRunStatus =
    | "PENDING"
    | "READY"
    | "RUNNING"
    | "RETRY_WAIT"
    | "SUCCEEDED"
    | "FAILED"
    | "SKIPPED"
    | "CANCELLED"
    | "REQUIRES_ATTENTION";