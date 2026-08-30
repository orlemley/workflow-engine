package workflow.engine.policy;

import java.time.Instant;
import workflow.engine.state.TaskAttemptSnapshot;

public interface TaskLeasePolicy {
    Instant getInitialExpirationTime(Instant startTime);

    Instant getRenewalExpirationTime(Instant currentTime, TaskAttemptSnapshot taskAttempt);

    int getMaxLeaseRecoveries();
}