package workflow.web.dto.workflow;

import java.util.Map;

public class TaskDefinitionDto {
    public String id;
    public TaskTypeDto type;
    public Map<String, Object> config;
    public RetryPolicyDto retryPolicy;
    public TaskConditionDto condition;
    public boolean allowSkipped;

    public TaskDefinitionDto(String id, TaskTypeDto type, Map<String, Object> config, RetryPolicyDto retryPolicy, TaskConditionDto condition, boolean allowSkipped) {
        this.id = id;
        this.type = type;
        this.config = config;
        this.retryPolicy = retryPolicy;
        this.condition = condition;
        this.allowSkipped = allowSkipped;
    }
}