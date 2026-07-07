package engine.execution;

public enum RetryStrategy {
    NONE,
    FIXED_DELAY,
    EXPONENTIAL_BACKOFF
}