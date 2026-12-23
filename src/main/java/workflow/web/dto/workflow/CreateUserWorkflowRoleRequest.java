package workflow.web.dto.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.UUID;

public class CreateUserWorkflowRoleRequest {
    public UUID userId;
    public WorkflowRole workflowRole;

    public CreateUserWorkflowRoleRequest(UUID userId, WorkflowRole workflowRole) {
        this.userId = userId;
        this.workflowRole = workflowRole;
    }
}