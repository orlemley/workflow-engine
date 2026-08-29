package workflow.web.persistence;

import workflow.web.dto.workflow.WorkflowDefinitionDto;
import workflow.web.dto.workflow.WorkflowLayoutDto;

import java.time.Instant;

public class StoredWorkflowDefinition {
    private final String id;
    private final String name;
    private final long version;
    private final Instant creationTime;
    private final Instant updateTime;
    private final WorkflowDefinitionDto workflowDefinition;
    private final WorkflowLayoutDto workflowLayout;

    public StoredWorkflowDefinition(String id, String name, long version, Instant creationTime, Instant updateTime, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.creationTime = creationTime;
        this.updateTime = updateTime;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreationTime() {
        return creationTime;
    }

    public Instant getUpdateTime() {
        return updateTime;
    }

    public WorkflowDefinitionDto getWorkflowDefinition() {
        return workflowDefinition;
    }

    public WorkflowLayoutDto getWorkflowLayout() {
        return workflowLayout;
    }
}