package engine.io;

import java.util.Map;

class TaskJson {
    public String id;
    public String type;
    public Map<String, Object> config;
    public RetryPolicyJson retryPolicy;
}