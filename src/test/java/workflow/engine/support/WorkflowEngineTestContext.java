package workflow.engine.support;

import workflow.engine.WorkflowEngine;
import workflow.engine.state.ExecutionStateManager;

public class WorkflowEngineTestContext {
    public final MutableClock clock;
    public final ExecutionStateManager stateManager;
    public final WorkflowEngine workflowEngine;
    public final ControllableExecutor taskExecutor;
    public final ControllableExecutor advanceExecutor;
    public final ControllableScheduledExecutor scheduledExecutor;

    public WorkflowEngineTestContext(MutableClock clock, ExecutionStateManager stateManager, WorkflowEngine workflowEngine, ControllableExecutor taskExecutor, ControllableExecutor advanceExecutor, ControllableScheduledExecutor scheduledExecutor) {
        this.clock = clock;
        this.stateManager = stateManager;
        this.workflowEngine = workflowEngine;
        this.taskExecutor = taskExecutor;
        this.advanceExecutor = advanceExecutor;
        this.scheduledExecutor = scheduledExecutor;
    }

    public void runUntilIdle() {
        boolean ran;

        do {
            ran = false;

            if (advanceExecutor.runNextTask()) {
                ran = true;
            }

            if (taskExecutor.runNextTask()) {
                ran = true;
            }
        } while (ran);
    }
}