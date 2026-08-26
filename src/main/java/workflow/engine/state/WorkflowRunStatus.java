package workflow.engine.state;

public enum WorkflowRunStatus {
    CREATED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    REQUIRES_ATTENTION;

    public boolean isTerminal() {
        switch (this) {
            case SUCCEEDED, FAILED, CANCELLED, REQUIRES_ATTENTION:
                return true;
            default:
                return false;
        }
    }
}