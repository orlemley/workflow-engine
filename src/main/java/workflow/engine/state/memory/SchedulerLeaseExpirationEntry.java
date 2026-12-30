package workflow.engine.state.memory;

import java.time.Instant;

public class SchedulerLeaseExpirationEntry implements Comparable<SchedulerLeaseExpirationEntry> {
    private final Instant leaseExpirationTime;
    private final String schedulerId;

    public SchedulerLeaseExpirationEntry(Instant leaseExpirationTime, String schedulerId) {
        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        this.leaseExpirationTime = leaseExpirationTime;
        this.schedulerId = schedulerId;
    }

    @Override
    public int compareTo(SchedulerLeaseExpirationEntry entry) {
        int leaseExpirationTimeComparison = leaseExpirationTime.compareTo(entry.getLeaseExpirationTime());

        if (leaseExpirationTimeComparison != 0) {
            return leaseExpirationTimeComparison;
        }

        return schedulerId.compareTo(entry.getSchedulerId());
    }

    public Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    public String getSchedulerId() {
        return schedulerId;
    }
}