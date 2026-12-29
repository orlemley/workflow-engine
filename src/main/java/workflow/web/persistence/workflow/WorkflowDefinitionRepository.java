package workflow.web.persistence.workflow;

import workflow.web.dto.workflow.CreateUserWorkflowRoleRequest;
import workflow.web.dto.workflow.CreateWorkflowRequest;
import workflow.web.dto.workflow.UpdateWorkflowRequest;
import workflow.web.dto.workflow.UserWorkflowRoleIdsResponse;
import workflow.web.persistence.authorization.WorkflowPermission;
import workflow.web.persistence.authorization.WorkflowRole;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface WorkflowDefinitionRepository {
    StoredWorkflowDefinition createWorkflowDefinition(
            CreateWorkflowRequest createWorkflowRequest,
            String resolvedSpaceId
    );

    UserWorkflowRoleIds createUserWorkflowRole(
            String workflowId,
            CreateUserWorkflowRoleRequest createUserWorkflowRoleRequest
    );

    Optional<StoredWorkflowDefinition> findWorkflowDefinition(
            String workflowId
    );

    Optional<StoredWorkflowDefinition> findWorkflowDefinitionForUpdate(
            String workflowId
    );

    List<StoredWorkflowDefinition> getWorkflowDefinitions();

    List<StoredWorkflowDefinition> getAuthorizedWorkflowDefinitions(
            UUID userId,
            WorkflowPermission workflowPermission
    );

    WorkflowUpdateResult updateWorkflowDefinition(
            String workflowId,
            UpdateWorkflowRequest updateWorkflowRequest
    );

    boolean deleteWorkflowDefinition(
            String workflowId
    );

    List<UserWorkflowRoles> getWorkflowRoles(
            String workflowId
    );

    List<WorkflowRole> getRolesForUserWorkflow(
            UUID userId,
            String workflowId
    );

    List<UserWorkflowRoleIds> addUserWorkflowRoles(
            UUID userId,
            String workflowId,
            Set<WorkflowRole> workflowRoles
    );

    List<UserWorkflowRoleIds> deleteUserWorkflowRoles(
            UUID userId,
            String workflowId,
            Set<WorkflowRole> workflowRoles
    );

    int addDefaultSpaceIdToWorkflows(
            String spaceId
    );
}