package workflow.web.dto.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.List;
import java.util.UUID;

public class UpdateUserWorkflowRolesRequest {
    public UUID userId;
    public List<WorkflowRole> workflowRoles;

    public UpdateUserWorkflowRolesRequest(UUID userId, List<WorkflowRole> workflowRoles) {
        this.userId = userId;
        this.workflowRoles = workflowRoles;
    }
}