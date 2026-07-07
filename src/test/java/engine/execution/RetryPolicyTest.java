package engine.execution;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class RetryPolicyTest {
    @Test
    void noneCreatesNoRetryPolicy() {
        RetryPolicy policy = RetryPolicy.none();

        assertEquals(RetryStrategy.NONE, policy.getStrategy());
        assertEquals(1, policy.getMaxAttempts());
        assertEquals(0, policy.getInitialDelayMillis());
    }

    @Test
    void fixedDelayCreatesFixedDelayPolicy() {
        RetryPolicy policy = RetryPolicy.fixedDelay(3, 1000);

        assertEquals(RetryStrategy.FIXED_DELAY, policy.getStrategy());
        assertEquals(3, policy.getMaxAttempts());
        assertEquals(1000, policy.getInitialDelayMillis());
    }

    @Test
    void exponentialBackoffCreatesExponentialBackoffPolicy() {
        RetryPolicy policy = RetryPolicy.exponentialBackoff(3, 1000);

        assertEquals(RetryStrategy.EXPONENTIAL_BACKOFF, policy.getStrategy());
        assertEquals(3, policy.getMaxAttempts());
        assertEquals(1000, policy.getInitialDelayMillis());
    }

    @Test
    void fixedDelayRejectsZeroAttempts() {
        assertThrows(IllegalArgumentException.class, () -> RetryPolicy.fixedDelay(0, 1000));
    }

    @Test
    void fixedDelayRejectsNegativeDelay() {
        assertThrows(IllegalArgumentException.class, () -> RetryPolicy.fixedDelay(3, -1000));
    }
}