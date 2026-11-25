package workflow.web.persistence.workflow;

public class WorkflowUpdateResult {
    private final StoredWorkflowDefinition storedWorkflowDefinition;
    private final UpdateStatus updateStatus;

    public WorkflowUpdateResult(StoredWorkflowDefinition storedWorkflowDefinition, UpdateStatus updateStatus) {
        if (storedWorkflowDefinition == null) {
            throw new IllegalArgumentException("Stored workflow definition cannot be null");
        }

        if (updateStatus == null) {
            throw new IllegalStateException("Update status cannot be null");
        }

        this.storedWorkflowDefinition = storedWorkflowDefinition;
        this.updateStatus = updateStatus;
    }

    public StoredWorkflowDefinition getStoredWorkflowDefinition() {
        return storedWorkflowDefinition;
    }

    public UpdateStatus getUpdateStatus() {
        return updateStatus;
    }
}