package engine.state.database.json;

import engine.policy.RetryStrategy;

public class RetryPolicyJson {
    public RetryStrategy strategy;
    public int maxAttempts;
    public long initialDelayMs;

    public RetryPolicyJson(RetryStrategy strategy, int maxAttempts, long initialDelayMs) {
        this.strategy = strategy;
        this.maxAttempts = maxAttempts;
        this.initialDelayMs = initialDelayMs;
    }

    public RetryPolicyJson() {}
}