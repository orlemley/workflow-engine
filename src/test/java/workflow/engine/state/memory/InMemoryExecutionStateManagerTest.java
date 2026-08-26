package workflow.engine.state.memory;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.ExecutionStateManagerTest;
import workflow.engine.support.MutableClock;

class InMemoryExecutionStateManagerTest extends ExecutionStateManagerTest {
    private final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    private final MutableClock mutableClock = new MutableClock(currentTime, ZoneOffset.UTC);

    @Override
    protected ExecutionStateManager createStateManager(Clock clock) {
        return new InMemoryExecutionStateManager(clock, new CompiledWorkflowHasher());
    }
}