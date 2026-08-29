package workflow.web.dto.workflow;

import java.time.Instant;

public class WorkflowResponse {
    public String id;
    public String name;
    public long version;
    public Instant creationTime;
    public Instant updateTime;
    public WorkflowDefinitionDto workflowDefinition;
    public WorkflowLayoutDto workflowLayout;

    public WorkflowResponse(String id, String name, long version, Instant creationTime, Instant updateTime, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.creationTime = creationTime;
        this.updateTime = updateTime;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
    }
}