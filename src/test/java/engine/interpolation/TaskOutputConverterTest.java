package engine.interpolation;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;

class TaskOutputConverterTest {

    @Test
    void leavesStringWithoutOutputReferenceUnchanged() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", "file text");

        Map<String, Object> config = Map.of("message", "message text");
        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(config, context);

        assertEquals("message text", convertedConfig.get("message"));
    }

    @Test
    void replacesSingleOutputReferenceWithTaskOutput() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", "message text");

        Map<String, Object> config = Map.of("text", "{{task-1.output}}");
        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(config, context);

        assertEquals("message text", convertedConfig.get("text"));
    }

    @Test
    void replacesOutputReferenceInsideLargerString() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", "file text");

        Map<String, Object> config = Map.of("message", "the file contained: {{task-1.output}}");
        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(config, context);

        assertEquals("the file contained: file text", convertedConfig.get("message"));
    }

    @Test
    void replacesMultipleOutputReferencesInSameString() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", "text 1");
        context.putOutput("task-2", "text 2");

        Map<String, Object> config = Map.of("message", "task-1: {{task-1.output}}; task-2: {{task-2.output}}");
        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(config, context);

        assertEquals("task-1: text 1; task-2: text 2", convertedConfig.get("message"));
    }

    @Test
    void allowsSpacesInsideOutputReference() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", "message text");

        Map<String, Object> config = Map.of("text", "{{ task-1.output }}");
        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(config, context);

        assertEquals("message text", convertedConfig.get("text"));
    }

    @Test
    void leavesNonStringValuesUnchanged() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", "message text");

        Map<String, Object> config = Map.of("number", 1, "boolean", true);
        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(config, context);

        assertEquals(1, convertedConfig.get("number"));
        assertEquals(true, convertedConfig.get("boolean"));
    }

    @Test
    void returnsEmptyMapWhenConfigIsNull() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();

        Map<String, Object> convertedConfig = taskOutputConverter.convertConfig(null, context);

        assertTrue(convertedConfig.isEmpty());
    }

    @Test
    void throwsWhenReferencedTaskOutputDoesNotExist() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();

        Map<String, Object> config = Map.of("text", "{{missing-task.output}}");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> taskOutputConverter.convertConfig(config, context));
        assertTrue(exception.getMessage().contains("missing-task"));
    }

    @Test
    void throwsWhenReferencedTaskOutputIsNull() {
        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        TaskContext context = new TaskContext();
        context.putOutput("task-1", null);

        Map<String, Object> config = Map.of("text", "{{task-1.output}}");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> taskOutputConverter.convertConfig(config, context));
        assertTrue(exception.getMessage().contains("task-1"));
    }
}