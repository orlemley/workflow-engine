package engine.execution;

public class RetryPolicy {
    private final int maxAttempts;
    private final long initialDelayMillis;
    private final RetryStrategy strategy;

    public RetryPolicy(RetryStrategy strategy, int maxAttempts, long initialDelayMillis) {
        if (strategy == null) {
            throw new IllegalArgumentException("Retry strategy cannot be null");
        }

        if (maxAttempts < 1) {
            throw new IllegalArgumentException("Max attempts must be at least 1");
        }

        if (initialDelayMillis < 0) {
            throw new IllegalArgumentException("Initial delay cannot be negative");
        }

        this.strategy = strategy;
        this.maxAttempts = maxAttempts;
        this.initialDelayMillis = initialDelayMillis;
    }

    public static RetryPolicy none() {
        return new RetryPolicy(RetryStrategy.NONE, 1, 0);
    }

    public static RetryPolicy fixedDelay(int maxAttempts, long delayMillis) {
        return new RetryPolicy(RetryStrategy.FIXED_DELAY, maxAttempts, delayMillis);
    }

    public static RetryPolicy exponentialBackoff(int maxAttempts, long initialDelayMillis) {
        return new RetryPolicy(RetryStrategy.EXPONENTIAL_BACKOFF, maxAttempts, initialDelayMillis);
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public long getInitialDelayMillis() {
        return initialDelayMillis;
    }

    public RetryStrategy getStrategy() {
        return strategy;
    }
}