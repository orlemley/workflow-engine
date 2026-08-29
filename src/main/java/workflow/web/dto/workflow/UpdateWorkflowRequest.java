package workflow.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UpdateWorkflowRequest {
    @NotBlank
    @Size(max = 200)
    public String name;

    public long expectedVersion;
    public WorkflowDefinitionDto workflowDefinition;
    public WorkflowLayoutDto workflowLayout;

    public UpdateWorkflowRequest(String name, long expectedVersion, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout) {
        this.name = name;
        this.expectedVersion = expectedVersion;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
    }
}