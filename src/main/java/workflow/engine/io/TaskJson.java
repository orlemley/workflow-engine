package workflow.engine.io;

import java.util.Map;

class TaskJson {
    public String id;
    public TaskTypeJson type;
    public Map<String, Object> config;
    public RetryPolicyJson retryPolicy;
    public TaskConditionJson condition;
    public Boolean allowSkipped;
}