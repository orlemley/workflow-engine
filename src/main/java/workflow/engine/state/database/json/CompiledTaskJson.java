package workflow.engine.state.database.json;

public class CompiledTaskJson {
    public String taskId;
    public TaskTypeJson taskTypeJson;
    public CompiledTaskInputJson compiledTaskInputJson;
    public RetryPolicyJson retryPolicyJson;
    public CompiledTaskConditionJson compiledTaskConditionJson;
    public boolean allowSkippedPredecessors;

    public CompiledTaskJson(String taskId, TaskTypeJson taskTypeJson, CompiledTaskInputJson compiledTaskInputJson, RetryPolicyJson retryPolicyJson, CompiledTaskConditionJson compiledTaskConditionJson, boolean allowSkippedPredecessors) {
        this.taskId = taskId;
        this.taskTypeJson = taskTypeJson;
        this.compiledTaskInputJson = compiledTaskInputJson;
        this.retryPolicyJson = retryPolicyJson;
        this.compiledTaskConditionJson = compiledTaskConditionJson;
        this.allowSkippedPredecessors = allowSkippedPredecessors;
    }

    public CompiledTaskJson() {}
}