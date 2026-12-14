package workflow.web.dto.workflow;

import workflow.web.persistence.authorization.WorkflowRole;

import java.util.List;
import java.util.UUID;

public class UserWorkflowRolesResponse {
    public UUID userId;
    public String userName;
    public List<WorkflowRole> workflowRoles;

    public UserWorkflowRolesResponse(UUID userId, String userName, List<WorkflowRole> workflowRoles) {
        this.userId = userId;
        this.userName = userName;
        this.workflowRoles = workflowRoles;
    }
}