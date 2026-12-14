package workflow.web.persistence.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.UUID;

public class UserWorkflowRoleIds {
    private final UUID userId;
    private final String workflowId;
    private final WorkflowRole workflowRole;

    public UserWorkflowRoleIds(UUID userId, String workflowId, WorkflowRole workflowRole) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (workflowRole == null) {
            throw new IllegalArgumentException("Workflow role cannot be null");
        }

        this.userId = userId;
        this.workflowId = workflowId;
        this.workflowRole = workflowRole;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public WorkflowRole getWorkflowRole() {
        return workflowRole;
    }
}