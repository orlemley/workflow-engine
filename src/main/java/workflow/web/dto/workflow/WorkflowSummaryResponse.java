package workflow.web.dto.workflow;

import java.time.Instant;

public class WorkflowSummaryResponse {
    public String id;
    public String name;
    public long version;
    public Instant creationTime;
    public Instant updateTime;
    public String spaceId;

    public WorkflowSummaryResponse(String id, String name, long version, Instant creationTime, Instant updateTime, String spaceId) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.creationTime = creationTime;
        this.updateTime = updateTime;
        this.spaceId = spaceId;
    }
}