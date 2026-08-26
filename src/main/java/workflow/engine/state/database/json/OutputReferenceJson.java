package workflow.engine.state.database.json;

public class OutputReferenceJson {
    public String taskId;
    public String outputName;

    public OutputReferenceJson(String taskId, String outputName) {
        this.taskId = taskId;
        this.outputName = outputName;
    }

    public OutputReferenceJson() {}
}