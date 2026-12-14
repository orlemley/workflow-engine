package workflow.web.dto.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.UUID;

public class CreateUserWorkflowRoleRequest {
    public UUID userId;
    public String workflowId;
    public WorkflowRole workflowRole;

    public CreateUserWorkflowRoleRequest(UUID userId, String workflowId, WorkflowRole workflowRole) {
        this.userId = userId;
        this.workflowId = workflowId;
        this.workflowRole = workflowRole;
    }
}