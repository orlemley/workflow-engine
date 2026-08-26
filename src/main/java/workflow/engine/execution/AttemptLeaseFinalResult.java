package workflow.engine.execution;

import java.time.Instant;

public class AttemptLeaseFinalResult {
    private final boolean ownershipLost;
    private final Instant leaseExpirationTime;
    private final long attemptVersion;

    public AttemptLeaseFinalResult(boolean ownershipLost, Instant leaseExpirationTime, long attemptVersion) {
        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        if (attemptVersion < 0) {
            throw new IllegalArgumentException("Attempt version cannot be less than 0");
        }

        this.ownershipLost = ownershipLost;
        this.leaseExpirationTime = leaseExpirationTime;
        this.attemptVersion = attemptVersion;
    }

    public boolean isOwnershipLost() {
        return ownershipLost;
    }

    public Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    public long getAttemptVersion() {
        return attemptVersion;
    }
}