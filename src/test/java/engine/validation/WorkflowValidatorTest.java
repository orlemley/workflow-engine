package engine.validation;

import java.util.Map;

import engine.task.OldTaskRegistry;
import engine.workflow.WorkflowDefinition;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.tasks.PrintMessageTaskFactory;
import engine.workflow.TaskDefinition;

class WorkflowValidatorTest {

    @Test
    void validWorkflowPassesValidation() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflowDefinition.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflowDefinition.addDependency("task-1", "task-2");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertDoesNotThrow(() -> validator.validate(workflowDefinition));
    }

    @Test
    void throwsWhenTaskTypeIsNotRegistered() {
        OldTaskRegistry registry = new OldTaskRegistry();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "unknown",
                Map.of(),
                RetryPolicy.none()
        ));

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflowDefinition));
    }

    @Test
    void throwsWhenDependencyHasMissingFromTask() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflowDefinition.addDependency("task-1", "task-2");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflowDefinition));
    }

    @Test
    void throwsWhenDependencyHasMissingToTask() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflowDefinition.addDependency("task-1", "task-2");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflowDefinition));
    }

    @Test
    void throwsWhenTaskDependsOnItself() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "test"),
                RetryPolicy.none()
        ));

        workflowDefinition.addDependency("task-1", "task-1");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflowDefinition));
    }
}