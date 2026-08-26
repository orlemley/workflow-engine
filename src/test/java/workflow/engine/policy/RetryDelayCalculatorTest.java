package workflow.engine.policy;

import org.junit.jupiter.api.Test;
import workflow.engine.policy.RetryDelayCalculator;
import workflow.engine.policy.RetryPolicy;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class RetryDelayCalculatorTest {
    private final RetryDelayCalculator retryDelayCalculator = new RetryDelayCalculator();

    @Test
    void returnsZeroDelayForNoRetry() {
        RetryPolicy retryPolicy = RetryPolicy.none();

        Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, 1);

        assertEquals(Duration.ZERO, retryDelay);
    }

    @Test
    void returnsFixedDelay() {
        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, 1);

        assertEquals(Duration.ofMillis(1000), retryDelay);
    }

    @Test
    void returnsSameFixedDelayForLaterAttempts() {
        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(5, 1000);

        assertEquals(Duration.ofMillis(1000), retryDelayCalculator.calculate(retryPolicy, 1));
        assertEquals(Duration.ofMillis(1000), retryDelayCalculator.calculate(retryPolicy, 2));
        assertEquals(Duration.ofMillis(1000), retryDelayCalculator.calculate(retryPolicy, 4));
    }

    @Test
    void returnsInitialDelayForFirstExponentialAttempt() {
        RetryPolicy retryPolicy = RetryPolicy.exponentialBackoff(5, 1000);

        Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, 1);

        assertEquals(Duration.ofMillis(1000), retryDelay);
    }

    @Test
    void doublesExponentialDelayForEachAttempt() {
        RetryPolicy retryPolicy = RetryPolicy.exponentialBackoff(5, 1000);

        assertEquals(Duration.ofMillis(1000), retryDelayCalculator.calculate(retryPolicy, 1));
        assertEquals(Duration.ofMillis(2000), retryDelayCalculator.calculate(retryPolicy, 2));
        assertEquals(Duration.ofMillis(4000), retryDelayCalculator.calculate(retryPolicy, 3));
        assertEquals(Duration.ofMillis(8000), retryDelayCalculator.calculate(retryPolicy, 4));
    }

    @Test
    void capsExponentialDelayAtLongMaxValue() {
        RetryPolicy retryPolicy = RetryPolicy.exponentialBackoff(100, Long.MAX_VALUE);

        Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, 2);

        assertEquals(Duration.ofMillis(Long.MAX_VALUE), retryDelay);
    }

    @Test
    void rejectsNullRetryPolicy() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> retryDelayCalculator.calculate(null, 1));

        assertEquals("Retry policy cannot be null", exception.getMessage());
    }

    @Test
    void rejectsAttemptNumberLessThanOne() {
        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> retryDelayCalculator.calculate(retryPolicy, 0));

        assertEquals("Attempt number cannot be less than 1", exception.getMessage());
    }

    @Test
    void allowsZeroRetryDelay() {
        RetryPolicy fixedDelayRetryPolicy = RetryPolicy.fixedDelay(3, 0);
        RetryPolicy exponentialBackoffRetryPolicy = RetryPolicy.exponentialBackoff(3, 0);

        assertEquals(Duration.ZERO, retryDelayCalculator.calculate(fixedDelayRetryPolicy, 1));
        assertEquals(Duration.ZERO, retryDelayCalculator.calculate(exponentialBackoffRetryPolicy, 3));
    }
}