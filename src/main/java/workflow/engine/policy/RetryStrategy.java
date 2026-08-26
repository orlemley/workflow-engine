package workflow.engine.policy;

public enum RetryStrategy {
    NONE,
    FIXED_DELAY,
    EXPONENTIAL_BACKOFF
}