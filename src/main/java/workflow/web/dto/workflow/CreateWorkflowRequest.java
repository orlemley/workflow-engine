package workflow.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateWorkflowRequest {
    @NotBlank
    @Size(max = 200)
    public String name;

    public WorkflowDefinitionDto workflowDefinition;
    public WorkflowLayoutDto workflowLayout;

    // nullable
    public String spaceId;

    public CreateWorkflowRequest(String name, String spaceId, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout) {
        this.name = name;
        this.spaceId = spaceId;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
    }
}