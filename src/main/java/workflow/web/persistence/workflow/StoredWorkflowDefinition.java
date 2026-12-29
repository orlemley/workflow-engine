package workflow.web.persistence.workflow;

import workflow.web.dto.workflow.WorkflowDefinitionDto;
import workflow.web.dto.workflow.WorkflowLayoutDto;

import java.time.Instant;

public class StoredWorkflowDefinition {
    private final String id;
    private final String name;
    private final long version;
    private final Instant creationTime;
    private final Instant updateTime;
    private final Instant archiveTime;
    private final WorkflowDefinitionDto workflowDefinition;
    private final WorkflowLayoutDto workflowLayout;
    private final String spaceId;

    public StoredWorkflowDefinition(String id, String name, long version, Instant creationTime, Instant updateTime, Instant archiveTime, WorkflowDefinitionDto workflowDefinition, WorkflowLayoutDto workflowLayout, String spaceId) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Workflow name cannot be null or blank");
        }

        this.id = id;
        this.name = name;
        this.version = version;
        this.creationTime = creationTime;
        this.updateTime = updateTime;
        this.archiveTime = archiveTime;
        this.workflowDefinition = workflowDefinition;
        this.workflowLayout = workflowLayout;
        this.spaceId = spaceId;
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

    public Instant getArchiveTime() {
        return archiveTime;
    }

    public WorkflowDefinitionDto getWorkflowDefinition() {
        return workflowDefinition;
    }

    public WorkflowLayoutDto getWorkflowLayout() {
        return workflowLayout;
    }

    public String getSpaceId() {
        return spaceId;
    }
}