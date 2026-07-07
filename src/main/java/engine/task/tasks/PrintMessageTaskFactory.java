package engine.task.tasks;

import engine.task.TaskFactory;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

import java.util.Map;

public class PrintMessageTaskFactory implements TaskFactory {
    @Override
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();

        Object rawMessage = config.get("message");

        if (!(rawMessage instanceof String)) {
            throw new IllegalArgumentException("Task '" + definition.getId() + "' requires a string config field named 'message'");
        }

        String message = (String) rawMessage;

        return new PrintMessageTask(message);
    }
}