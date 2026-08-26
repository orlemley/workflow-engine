package workflow.engine.workflow;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.policy.RetryStrategy;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.TaskDefinition;
import workflow.engine.workflow.WorkflowDefinition;

class WorkflowDefinitionTest {
    @Test
    void storesTasksAndDependencies() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");
        TaskDefinition task1 = new TaskDefinition("task-1", new TaskType("test", 1), Map.of(), RetryPolicy.none(), null, false);
        TaskDefinition task2 = new TaskDefinition("task-2", new TaskType("test", 1), Map.of(), RetryPolicy.none(), null, false);

        workflow.addTask(task1);
        workflow.addTask(task2);
        workflow.addDependency("task-1", "task-2");

        assertSame(task1, workflow.getTaskDefinitions().get("task-1"));
        assertEquals(1, workflow.getDependencies().size());
        assertEquals("task-1", workflow.getDependencies().get(0).getPrerequisiteTaskId());
        assertEquals("task-2", workflow.getDependencies().get(0).getDependentTaskId());
        assertThrows(UnsupportedOperationException.class, () -> workflow.getTaskDefinitions().put("task-3", new TaskDefinition("task-3", new TaskType("test", 1), Map.of(), RetryPolicy.none(), null, false)));
        assertThrows(UnsupportedOperationException.class, () -> workflow.getDependencies().clear());
    }

    @Test
    void rejectsDuplicateTaskIds() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow");
        workflow.addTask(new TaskDefinition("task-1", new TaskType("test", 1), Map.of(), RetryPolicy.none(), null, false));

        assertThrows(IllegalArgumentException.class, () -> workflow.addTask(new TaskDefinition("task-1", new TaskType("test", 1), Map.of(), RetryPolicy.none(), null, false)));
    }

    @Test
    void taskDefinitionDefaultsConfigAndRetryPolicy() {
        TaskDefinition definition = new TaskDefinition("task-1", new TaskType("test", 1), null, null, null, false);

        assertEquals(Map.of(), definition.getConfig());
        assertEquals(RetryStrategy.NONE, definition.getRetryPolicy().getStrategy());
        assertEquals(1, definition.getRetryPolicy().getMaxAttempts());
    }
}
