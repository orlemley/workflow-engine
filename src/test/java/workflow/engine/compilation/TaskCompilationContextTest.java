package workflow.engine.compilation;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.support.TestHelpers;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskRegistryBuilder;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.TaskDefinition;

class TaskCompilationContextTest {
    private TaskRegistry registry;
    private Map<String, TaskDefinition> definitions;

    @BeforeEach
    void setUp() {
        TaskType type = new TaskType("basic", 1);

        registry = new TaskRegistryBuilder()
                .register(TestHelpers.createBasicTestRegistration(type))
                .buildTaskRegistry();

        definitions = new LinkedHashMap<>();
        definitions.put("task-1", TestHelpers.createBasicTaskWithEmptyInput("task-1"));
        definitions.put("task-2", TestHelpers.createBasicTaskWithEmptyInput("task-2"));
    }

    @Test
    void exposesCurrentTaskAndOtherDefinitions() {
        TaskCompilationContext context = new TaskCompilationContext("task-1", definitions, registry);

        assertEquals("task-1", context.getCurrentTaskId());
        assertSame(registry, context.getTaskRegistry());
        assertSame(definitions.get("task-1"), context.getCurrentTaskDefinition());
        assertSame(definitions.get("task-2"), context.getTaskDefinition("task-2"));
        assertTrue(context.containsTask("task-1"));
        assertTrue(context.containsTask("task-2"));
        assertFalse(context.containsTask("missing-task"));
        assertNull(context.getTaskDefinition("missing-task"));
    }

    @Test
    void copiesTaskDefinitions() {
        TaskCompilationContext context = new TaskCompilationContext("task-1", definitions, registry);

        definitions.put("task-3", TestHelpers.createBasicTaskWithEmptyInput("task-3"));

        assertFalse(context.containsTask("task-3"));
    }

    @Test
    void returnedTaskDefinitionsMapIsUnmodifiable() {
        TaskCompilationContext context = new TaskCompilationContext("task-1", definitions, registry);

        assertThrows(UnsupportedOperationException.class, () -> context.getTaskDefinitions().put("task-2", TestHelpers.createBasicTaskWithEmptyInput("task-2")));
    }

    @Test
    void throwsIfCurrentTaskMissingFromDefinitions() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskCompilationContext("missing-task", definitions, registry));

        assertEquals("Current task does not exist in task definitions: missing-task", exception.getMessage());
    }

    @Test
    void throwsIfInvalidConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> new TaskCompilationContext(null, definitions, registry));
        assertThrows(IllegalArgumentException.class, () -> new TaskCompilationContext("   ", definitions, registry));
        assertThrows(IllegalArgumentException.class, () -> new TaskCompilationContext("task-1", null, registry));
        assertThrows(IllegalArgumentException.class, () -> new TaskCompilationContext("task-1", definitions, null));
    }
}