package workflow.web.dto.compiledworkflow;

public class CompiledTaskSummaryDto {
    public String taskId;
    public String taskTypeName;
    public int taskTypeVersion;

    public CompiledTaskSummaryDto(String taskId, String taskTypeName, int taskTypeVersion) {
        this.taskId = taskId;
        this.taskTypeName = taskTypeName;
        this.taskTypeVersion = taskTypeVersion;
    }
}