package workflow.web.dto.tasktype;

public class TaskTypeResponse {
    public TaskTypeDto taskType;
    public SchemaDto inputSchema;
    public SchemaDto outputSchema;

    public TaskTypeResponse(TaskTypeDto taskType, SchemaDto inputSchema, SchemaDto outputSchema) {
        this.taskType = taskType;
        this.inputSchema = inputSchema;
        this.outputSchema = outputSchema;
    }
}