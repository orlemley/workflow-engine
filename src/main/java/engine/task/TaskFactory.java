package engine.task;

import java.util.Map;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

public interface TaskFactory {
    WorkflowTask create(TaskDefinition definition);
}