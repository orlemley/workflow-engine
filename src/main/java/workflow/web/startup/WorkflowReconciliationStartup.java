package workflow.web.startup;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import workflow.engine.WorkflowEngine;

@Component
public class WorkflowReconciliationStartup {
    private final WorkflowEngine workflowEngine;

    public WorkflowReconciliationStartup(WorkflowEngine workflowEngine) {
        this.workflowEngine = workflowEngine;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startWorkflowReconciliation() {
        workflowEngine.startWorkflowReconciliation();
    }
}