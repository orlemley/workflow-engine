package workflow.engine.compilation;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.compilation.value.LiteralValue;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.task.TaskType;

class CompiledTaskTest {
    @Test
    void storesCompiledTaskProperties() {
        TaskType type = new TaskType("test", 1);
        CompiledTaskInput input = new CompiledTaskInput(new ObjectValue(Map.of("text", new LiteralValue("example text"))));
        RetryPolicy retryPolicy = RetryPolicy.none();

        CompiledTask task = new CompiledTask("task-1", type, input, retryPolicy, null, false);

        assertEquals("task-1", task.getTaskId());
        assertSame(type, task.getType());
        assertSame(input, task.getCompiledTaskInput());
        assertSame(retryPolicy, task.getRetryPolicy());
    }

    @Test
    void throwsIfBlankTaskId() {
        assertThrows(IllegalArgumentException.class, () -> new CompiledTask("   ", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none(), null, false));
    }

    @Test
    void throwsIfNullTaskId() {
        assertThrows(IllegalArgumentException.class, () -> new CompiledTask(null, new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none(), null, false));
    }

    @Test
    void throwsIfNullType() {
        assertThrows(IllegalArgumentException.class, () -> new CompiledTask("task-1", null, new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none(), null, false));
    }

    @Test
    void throwsIfNullInput() {
        assertThrows(IllegalArgumentException.class, () -> new CompiledTask("task-1", new TaskType("test", 1), null, RetryPolicy.none(), null, false));
    }

    @Test
    void throwsIfNullRetryPolicy() {
        assertThrows(IllegalArgumentException.class, () -> new CompiledTask("task-1", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), null, null, false));
    }
}