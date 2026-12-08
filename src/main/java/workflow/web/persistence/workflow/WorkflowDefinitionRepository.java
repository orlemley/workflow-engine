package workflow.web.persistence.workflow;

import workflow.web.dto.workflow.CreateWorkflowRequest;
import workflow.web.dto.workflow.UpdateWorkflowRequest;
import workflow.web.persistence.authorization.WorkflowPermission;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowDefinitionRepository {
    StoredWorkflowDefinition createWorkflowDefinition(
            CreateWorkflowRequest createWorkflowRequest
    );

    Optional<StoredWorkflowDefinition> findWorkflowDefinition(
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
}