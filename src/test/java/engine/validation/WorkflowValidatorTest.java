package engine.validation;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.TaskRegistry;
import engine.task.tasks.PrintMessageTaskFactory;
import engine.workflow.TaskDefinition;
import engine.workflow.Workflow;

class WorkflowValidatorTest {

    @Test
    void validWorkflowPassesValidation() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflow.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflow.addDependency("task-1", "task-2");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertDoesNotThrow(() -> validator.validate(workflow));
    }

    @Test
    void throwsWhenTaskTypeIsNotRegistered() {
        TaskRegistry registry = new TaskRegistry();

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "unknown",
                Map.of(),
                RetryPolicy.none()
        ));

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflow));
    }

    @Test
    void throwsWhenDependencyHasMissingFromTask() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflow.addDependency("task-1", "task-2");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflow));
    }

    @Test
    void throwsWhenDependencyHasMissingToTask() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflow.addDependency("task-1", "task-2");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflow));
    }

    @Test
    void throwsWhenTaskDependsOnItself() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "test"),
                RetryPolicy.none()
        ));

        workflow.addDependency("task-1", "task-1");

        WorkflowValidator validator = new WorkflowValidator(registry);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(workflow));
    }
}