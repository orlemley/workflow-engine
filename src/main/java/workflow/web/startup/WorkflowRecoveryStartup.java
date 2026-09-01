package workflow.web.startup;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import workflow.engine.WorkflowEngine;

@Component
public class WorkflowRecoveryStartup {
    private final WorkflowEngine workflowEngine;

    public WorkflowRecoveryStartup(WorkflowEngine workflowEngine) {
        this.workflowEngine = workflowEngine;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverStartedWorkflows() {
        workflowEngine.scheduleStartupWakeUps();
        workflowEngine.advanceStartedWorkflowRuns();
    }
}