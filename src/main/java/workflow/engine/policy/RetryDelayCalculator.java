package workflow.engine.policy;

import java.time.Duration;

public class RetryDelayCalculator {
    public Duration calculate(RetryPolicy retryPolicy, int attemptNumber) {
        if (retryPolicy == null) {
            throw new IllegalArgumentException("Retry policy cannot be null");
        }

        if (attemptNumber < 1) {
            throw new IllegalArgumentException("Attempt number cannot be less than 1");
        }

        RetryStrategy retryStrategy = retryPolicy.getStrategy();

        if (retryStrategy == null) {
            throw new IllegalArgumentException("Retry policy strategy cannot be null");
        }

        switch (retryStrategy) {
            case NONE:
                return Duration.ZERO;
            case FIXED_DELAY:
                return Duration.ofMillis(retryPolicy.getInitialDelayMs());
            case EXPONENTIAL_BACKOFF:
                return Duration.ofMillis(
                        (long) Math.min(
                            (retryPolicy.getInitialDelayMs() * Math.pow(2, attemptNumber - 1)),
                            Long.MAX_VALUE
                        )
                );
            default:
                throw new IllegalArgumentException("Retry policy must contain a valid retry strategy");
        }
    }
}