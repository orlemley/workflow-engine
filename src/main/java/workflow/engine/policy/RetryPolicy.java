package workflow.engine.policy;

public class RetryPolicy {
    private final int maxAttempts;
    private final long initialDelayMs;
    private final RetryStrategy strategy;

    public RetryPolicy(RetryStrategy strategy, int maxAttempts, long initialDelayMs) {
        if (strategy == null) {
            throw new IllegalArgumentException("Retry strategy cannot be null");
        }

        if (maxAttempts < 1) {
            throw new IllegalArgumentException("Max attempts must be at least 1");
        }

        if (initialDelayMs < 0) {
            throw new IllegalArgumentException("Initial delay cannot be negative");
        }

        this.strategy = strategy;
        this.maxAttempts = maxAttempts;
        this.initialDelayMs = initialDelayMs;
    }

    public static RetryPolicy none() {
        return new RetryPolicy(RetryStrategy.NONE, 1, 0);
    }

    public static RetryPolicy fixedDelay(int maxAttempts, long delayMs) {
        return new RetryPolicy(RetryStrategy.FIXED_DELAY, maxAttempts, delayMs);
    }

    public static RetryPolicy exponentialBackoff(int maxAttempts, long initialDelayMs) {
        return new RetryPolicy(RetryStrategy.EXPONENTIAL_BACKOFF, maxAttempts, initialDelayMs);
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public long getInitialDelayMs() {
        return initialDelayMs;
    }

    public RetryStrategy getStrategy() {
        return strategy;
    }
}