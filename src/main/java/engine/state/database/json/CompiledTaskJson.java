package engine.state.database.json;

public class CompiledTaskJson {
    public String taskId;
    public TaskTypeJson taskTypeJson;
    public CompiledTaskInputJson compiledTaskInputJson;
    public RetryPolicyJson retryPolicyJson;

    public CompiledTaskJson(String taskId, TaskTypeJson taskTypeJson, CompiledTaskInputJson compiledTaskInputJson, RetryPolicyJson retryPolicyJson) {
        this.taskId = taskId;
        this.taskTypeJson = taskTypeJson;
        this.compiledTaskInputJson = compiledTaskInputJson;
        this.retryPolicyJson = retryPolicyJson;
    }

    public CompiledTaskJson() {}
}