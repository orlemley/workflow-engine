package workflow.web.services;

import org.apache.catalina.Store;
import org.springframework.stereotype.Service;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import workflow.web.dto.tasktype.SchemaDto;
import workflow.web.dto.tasktype.TaskTypeResponse;
import workflow.web.dto.workflow.CreateWorkflowRequest;
import workflow.web.dto.workflow.UpdateWorkflowRequest;
import workflow.web.dto.workflow.WorkflowDefinitionDto;
import workflow.web.dto.workflow.WorkflowResponse;
import workflow.web.exceptions.WorkflowNotFoundException;
import workflow.web.exceptions.WorkflowVersionConflictException;
import workflow.web.mappers.SchemaMapper;
import workflow.web.mappers.WorkflowDefinitionMapper;
import workflow.web.persistence.StoredWorkflowDefinition;
import workflow.web.persistence.UpdateStatus;
import workflow.web.persistence.WorkflowDefinitionRepository;
import workflow.web.persistence.WorkflowUpdateResult;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Service
public class WorkflowService {
    private final WorkflowDefinitionRepository workflowDefinitionRepository;

    public WorkflowService(WorkflowDefinitionRepository workflowDefinitionRepository) {
        this.workflowDefinitionRepository = workflowDefinitionRepository;
    }

    public WorkflowResponse createWorkflow(CreateWorkflowRequest createWorkflowRequest) {
        StoredWorkflowDefinition storedWorkflowDefinition = workflowDefinitionRepository.createWorkflowDefinition(createWorkflowRequest);

        return convertToWorkflowResponse(storedWorkflowDefinition);
    }

    public List<WorkflowResponse> getWorkflows() {
        List<StoredWorkflowDefinition> storedWorkflowDefinitions = workflowDefinitionRepository.getWorkflowDefinitions();
        List<WorkflowResponse> workflowResponses = new ArrayList<>();

        for (StoredWorkflowDefinition storedWorkflowDefinition : storedWorkflowDefinitions) {
            WorkflowResponse workflowResponse = convertToWorkflowResponse(storedWorkflowDefinition);

            workflowResponses.add(workflowResponse);
        }

        return workflowResponses;
    }

    public WorkflowResponse getWorkflow(String workflowId) {
        Optional<StoredWorkflowDefinition> optionalStoredWorkflowDefinition = workflowDefinitionRepository.findWorkflowDefinition(workflowId);

        if (optionalStoredWorkflowDefinition.isPresent()) {
            StoredWorkflowDefinition storedWorkflowDefinition = optionalStoredWorkflowDefinition.get();

            return convertToWorkflowResponse(storedWorkflowDefinition);
        } else {
            throw new WorkflowNotFoundException("Workflow definition '" + workflowId + "' does not exist");
        }
    }

    public WorkflowResponse saveWorkflow(String workflowId, UpdateWorkflowRequest saveWorkflowRequest) {
        WorkflowUpdateResult workflowUpdateResult = workflowDefinitionRepository.updateWorkflowDefinition(workflowId, saveWorkflowRequest);

        UpdateStatus updateStatus = workflowUpdateResult.getUpdateStatus();

        switch (updateStatus) {
            case UPDATED:
                return convertToWorkflowResponse(workflowUpdateResult.getStoredWorkflowDefinition());
            case NOT_FOUND:
                throw new WorkflowNotFoundException(workflowId);
            case VERSION_CONFLICT:
                throw new WorkflowVersionConflictException(workflowId, saveWorkflowRequest.expectedVersion);
            default:
                throw new IllegalStateException("Unrecognized update status: " + updateStatus);
        }
    }

    public boolean deleteWorkflow(String workflowId) {
        boolean deleted = workflowDefinitionRepository.deleteWorkflowDefinition(workflowId);

        return deleted;
    }

    private WorkflowResponse convertToWorkflowResponse(StoredWorkflowDefinition storedWorkflowDefinition) {
        return new WorkflowResponse(
                storedWorkflowDefinition.getId(),
                storedWorkflowDefinition.getName(),
                storedWorkflowDefinition.getVersion(),
                storedWorkflowDefinition.getCreationTime(),
                storedWorkflowDefinition.getUpdateTime(),
                storedWorkflowDefinition.getWorkflowDefinition(),
                storedWorkflowDefinition.getWorkflowLayout()
        );
    }
}