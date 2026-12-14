package workflow.web.persistence.workflow;

import workflow.web.persistence.UpdateStatus;

public class WorkflowUpdateResult {
    private final StoredWorkflowDefinition storedWorkflowDefinition;
    private final UpdateStatus updateStatus;

    public WorkflowUpdateResult(StoredWorkflowDefinition storedWorkflowDefinition, UpdateStatus updateStatus) {
        if (storedWorkflowDefinition == null && updateStatus == UpdateStatus.UPDATED) {
            throw new IllegalArgumentException("Stored workflow definition cannot be null when updated status is UPDATED");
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