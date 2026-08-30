package workflow.engine.policy;

import workflow.engine.state.TaskAttemptSnapshot;

import java.time.Duration;
import java.time.Instant;

public class FixedDurationTaskLeasePolicy implements TaskLeasePolicy {
    private final Duration initialDuration;
    private final Duration renewalDuration;
    private final int maxLeaseRecoveries;

    public FixedDurationTaskLeasePolicy(Duration initialDuration, Duration renewalDuration, int maxLeaseRecoveries) {
        if (initialDuration == null) {
            throw new IllegalArgumentException("Initial duration cannot be null");
        }

        if (renewalDuration == null) {
            throw new IllegalArgumentException("Renewal duration cannot be null");
        }

        if (maxLeaseRecoveries < 0) {
            throw new IllegalArgumentException("Max lease recoveries cannot be less than 0");
        }

        this.initialDuration = initialDuration;
        this.renewalDuration = renewalDuration;
        this.maxLeaseRecoveries = maxLeaseRecoveries;
    }

    public FixedDurationTaskLeasePolicy(Duration initialDuration, Duration renewalDuration) {
        if (initialDuration == null) {
            throw new IllegalArgumentException("Initial duration cannot be null");
        }

        if (renewalDuration == null) {
            throw new IllegalArgumentException("Renewal duration cannot be null");
        }

        this.initialDuration = initialDuration;
        this.renewalDuration = renewalDuration;
        this.maxLeaseRecoveries = 0;
    }

    @Override
    public Instant getInitialExpirationTime(Instant startTime) {
        return startTime.plus(initialDuration);
    }

    @Override
    public Instant getRenewalExpirationTime(Instant currentTime, TaskAttemptSnapshot taskAttempt) {
        return currentTime.plus(renewalDuration);
    }

    public int getMaxLeaseRecoveries() {
        return maxLeaseRecoveries;
    }
}