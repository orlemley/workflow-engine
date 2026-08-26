package workflow.engine.io;

class RetryPolicyJson {
    public String strategy;
    public Integer maxAttempts;
    public Long initialDelayMs;
}