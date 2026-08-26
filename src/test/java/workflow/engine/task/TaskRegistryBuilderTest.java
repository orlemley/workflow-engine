package workflow.engine.task;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.support.TestHelpers;
import workflow.engine.support.implementations.basic.ExampleTaskInput;
import workflow.engine.support.implementations.basic.ExampleTaskOutput;

class TaskRegistryBuilderTest {
    @Test
    void registersAndRetrievesRegistration() {
        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(new TaskType("basic", 1));

        TaskRegistryBuilder registryBuilder = new TaskRegistryBuilder();

        registryBuilder.register(registration);

        TaskRegistry registry = registryBuilder.buildTaskRegistry();


        assertTrue(registry.hasRegistered(new TaskType("basic", 1)));
        assertSame(registration, registry.getRegistration(new TaskType("basic", 1)));
    }

    @Test
    void throwsIfDuplicateTaskType() {
        TaskRegistryBuilder builder = new TaskRegistryBuilder();
        builder.register(TestHelpers.createBasicTestRegistration(new TaskType("basic", 1)));

        assertThrows(IllegalArgumentException.class, () -> builder.register(TestHelpers.createBasicTestRegistration(new TaskType("basic", 1))));
    }

    @Test
    void registryDoesNotChangeWhenBuilderChanges() {
        TaskRegistryBuilder builder = new TaskRegistryBuilder();
        builder.register(TestHelpers.createBasicTestRegistration(new TaskType("basic.first", 1)));

        TaskRegistry registry = builder.buildTaskRegistry();

        builder.register(TestHelpers.createBasicTestRegistration(new TaskType("basic.second", 1)));

        assertFalse(registry.hasRegistered(new TaskType("basic.second", 1)));
    }
}