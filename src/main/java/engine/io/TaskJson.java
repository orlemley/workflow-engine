package engine.io;

import java.util.Map;
import engine.task.TaskType;

class TaskJson {
    public String id;
    public TaskTypeJson type;
    public Map<String, Object> config;
    public RetryPolicyJson retryPolicy;
    public TaskConditionJson taskConditionJson;
    public Boolean allowSkippedPredecessors;
}