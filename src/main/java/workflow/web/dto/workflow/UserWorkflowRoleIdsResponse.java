package workflow.web.dto.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.UUID;

public class UserWorkflowRoleIdsResponse {
    public String workflowId;
    public UUID userId;
    public WorkflowRole workflowRole;

    public UserWorkflowRoleIdsResponse(String workflowId, UUID userId, WorkflowRole workflowRole) {
        this.workflowId = workflowId;
        this.userId = userId;
        this.workflowRole = workflowRole;
    }
}