package workflow.web.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateWorkflowRequest {
    @NotBlank
    @Size(max = 200)
    public String name;

    public WorkflowDefinitionDto workflowDefinition;
    public WorkflowLayoutDto workflowLayout;

    public CreateWorkflowRequest(String name, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout) {
        this.name = name;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
    }
}