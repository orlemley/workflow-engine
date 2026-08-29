package workflow.web.persistence;

public class WorkflowUpdateResult {
    private final StoredWorkflowDefinition storedWorkflowDefinition;
    private final UpdateStatus updateStatus;

    public WorkflowUpdateResult(StoredWorkflowDefinition storedWorkflowDefinition, UpdateStatus updateStatus) {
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