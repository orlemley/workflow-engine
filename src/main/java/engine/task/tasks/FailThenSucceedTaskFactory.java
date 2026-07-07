package engine.task.tasks;

import java.util.Map;
import engine.task.TaskFactory;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

public class FailThenSucceedTaskFactory implements TaskFactory {
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();

        Object rawFailuresBeforeSuccess = config.get("failuresBeforeSuccess");
        Object rawFailureMessage = config.get("failureMessage");
        Object rawSuccessMessage = config.get("successMessage");

        if (!(rawFailuresBeforeSuccess instanceof Integer)) {
            throw new IllegalArgumentException("Task '" + definition.getId() + "' requires an int config field named 'failuresBeforeSuccess'");
        }

        if (!(rawFailureMessage instanceof String)) {
            throw new IllegalArgumentException("Task '" + definition.getId() + "' requires a string config field named 'failureMessage'");
        }

        if (!(rawSuccessMessage instanceof String)) {
            throw new IllegalArgumentException("Task '" + definition.getId() + "' requires a string config field named 'successMessage'");
        }

        int failuresBeforeSuccess = (Integer) rawFailuresBeforeSuccess;
        String failureMessage = (String) rawFailureMessage;
        String successMessage = (String) rawSuccessMessage;

        return new FailThenSucceedTask(failuresBeforeSuccess, failureMessage, successMessage);
    }
}