package engine.policy;

import java.time.Instant;
import engine.state.TaskAttemptSnapshot;

public interface TaskLeasePolicy {
    Instant getInitialExpirationTime(Instant startTime);

    Instant getRenewalExpirationTime(Instant currentTime, TaskAttemptSnapshot taskAttempt);
}