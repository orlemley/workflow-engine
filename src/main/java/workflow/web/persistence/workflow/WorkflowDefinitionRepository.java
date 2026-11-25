package workflow.web.persistence.workflow;

import workflow.web.dto.workflow.CreateWorkflowRequest;
import workflow.web.dto.workflow.UpdateWorkflowRequest;

import java.util.List;
import java.util.Optional;

public interface WorkflowDefinitionRepository {
    StoredWorkflowDefinition createWorkflowDefinition(
            CreateWorkflowRequest createWorkflowRequest
    );

    Optional<StoredWorkflowDefinition> findWorkflowDefinition(
            String workflowId
    );

    List<StoredWorkflowDefinition> getWorkflowDefinitions();

    WorkflowUpdateResult updateWorkflowDefinition(
            String workflowId,
            UpdateWorkflowRequest updateWorkflowRequest
    );

    boolean deleteWorkflowDefinition(
            String workflowId
    );
}