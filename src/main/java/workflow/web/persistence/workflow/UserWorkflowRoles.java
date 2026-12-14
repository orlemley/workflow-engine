package workflow.web.persistence.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.List;
import java.util.UUID;

public class UserWorkflowRoles {
    private final UUID userId;
    private final String userName;
    private final List<WorkflowRole> workflowRoles;

    public UserWorkflowRoles(UUID userId, String userName, List<WorkflowRole> workflowRoles) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("User name cannot be null or blank");
        }

        if (workflowRoles == null) {
            throw new IllegalArgumentException("Workflow roles list cannot be null");
        }

        for (WorkflowRole workflowRole : workflowRoles) {
            if (workflowRole == null) {
                throw new IllegalArgumentException("Workflow role cannot be null");
            }
        }

        this.userId = userId;
        this.userName = userName;
        this.workflowRoles = workflowRoles;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public List<WorkflowRole> getWorkflowRoles() {
        return workflowRoles;
    }
}