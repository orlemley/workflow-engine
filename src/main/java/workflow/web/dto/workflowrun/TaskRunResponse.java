package workflow.web.dto.workflowrun;

import workflow.engine.state.TaskRunStatus;
import workflow.engine.values.ImmutableValues;

import java.time.Instant;
import java.util.Map;

public class TaskRunResponse {
    public String taskId;
    public TaskRunStatus taskRunStatus;
    public Map<String, Object> output;
    public TaskFailureDto taskFailure;
    public Instant creationTime;
    public Instant readyTime;
    public Instant startTime;
    public Instant completionTime;

    public TaskRunResponse(String taskId, TaskRunStatus taskRunStatus, Map<String, Object> output, TaskFailureDto taskFailure, Instant creationTime, Instant readyTime, Instant startTime, Instant completionTime) {
        this.taskId = taskId;
        this.taskRunStatus = taskRunStatus;
        this.output = ImmutableValues.deepImmutableCopyMap(output);
        this.taskFailure = taskFailure;
        this.creationTime = creationTime;
        this.readyTime = readyTime;
        this.startTime = startTime;
        this.completionTime = completionTime;
    }
}