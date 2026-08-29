package workflow.web.dto.workflow;

public class UpdateWorkflowRequest {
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