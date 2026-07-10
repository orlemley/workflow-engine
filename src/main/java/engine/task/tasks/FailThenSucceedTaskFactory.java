package engine.task.tasks;

import java.util.Map;

import engine.task.ConfigErrors;
import engine.task.TaskFactory;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

public class FailThenSucceedTaskFactory implements TaskFactory {
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();
        String taskId = definition.getId();

        Object rawFailuresBeforeSuccess = config.get("failuresBeforeSuccess");

        if (!(rawFailuresBeforeSuccess instanceof Integer)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "integer", "failuresBeforeSuccess"));
        }

        Object rawFailureMessage = config.get("failureMessage");

        if (!(rawFailureMessage instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "failureMessage"));
        }

        Object rawSuccessMessage = config.get("successMessage");

        if (!(rawSuccessMessage instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "successMessage"));
        }

        int failuresBeforeSuccess = (Integer) rawFailuresBeforeSuccess;
        String failureMessage = (String) rawFailureMessage;
        String successMessage = (String) rawSuccessMessage;

        return new FailThenSucceedTask(failuresBeforeSuccess, failureMessage, successMessage);
    }
}