package engine.task.tasks;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

class PrintMessageTaskFactoryTest {

    @Test
    void createsPrintMessageTaskWhenMessageConfigIsValid() {
        PrintMessageTaskFactory factory = new PrintMessageTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "test"),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void createdTaskExecutesSuccessfully() {
        PrintMessageTaskFactory factory = new PrintMessageTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "test"),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
    }

    @Test
    void throwsWhenMessageConfigIsMissing() {
        PrintMessageTaskFactory factory = new PrintMessageTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "print.message",
                Map.of(),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenMessageConfigIsNotString() {
        PrintMessageTaskFactory factory = new PrintMessageTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", 1),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }
}