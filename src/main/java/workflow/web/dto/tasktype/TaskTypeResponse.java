package workflow.web.dto.tasktype;

public class TaskTypeResponse {
    public String name;
    public int version;
    public SchemaDto inputSchema;
    public SchemaDto outputSchema;

    public TaskTypeResponse(String name, int version, SchemaDto inputSchema, SchemaDto outputSchema) {
        this.name = name;
        this.version = version;
        this.inputSchema = inputSchema;
        this.outputSchema = outputSchema;
    }
}