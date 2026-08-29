package workflow.web.dto.workflow;

public class CreateWorkflowRequest {
    public String name;
    public WorkflowDefinitionDto workflowDefinition;
    public WorkflowLayoutDto workflowLayout;

    public CreateWorkflowRequest(String name, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout) {
        this.name = name;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
    }
}