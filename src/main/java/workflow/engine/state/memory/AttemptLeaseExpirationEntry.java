package workflow.engine.state.memory;

import java.time.Instant;

public class AttemptLeaseExpirationEntry implements Comparable<AttemptLeaseExpirationEntry> {
    private final Instant leaseExpirationTime;
    private final String attemptId;
    private final long attemptVersion;

    public AttemptLeaseExpirationEntry(Instant leaseExpirationTime, String attemptId, long attemptVersion) {
        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (attemptVersion < 0) {
            throw new IllegalArgumentException("Attempt version cannot be less than 0");
        }

        this.leaseExpirationTime = leaseExpirationTime;
        this.attemptId = attemptId;
        this.attemptVersion = attemptVersion;
    }

    @Override
    public int compareTo(AttemptLeaseExpirationEntry entry) {
        int leaseExpirationTimeComparison = leaseExpirationTime.compareTo(entry.getLeaseExpirationTime());

        if (leaseExpirationTimeComparison != 0) {
            return leaseExpirationTimeComparison;
        }

        int attemptIdComparison = attemptId.compareTo(entry.getAttemptId());

        if (attemptIdComparison != 0) {
            return attemptIdComparison;
        }

        return Long.compare(attemptVersion, entry.getAttemptVersion());
    }

    public Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    public String getAttemptId() {
        return attemptId;
    }

    public long getAttemptVersion() {
        return attemptVersion;
    }
}