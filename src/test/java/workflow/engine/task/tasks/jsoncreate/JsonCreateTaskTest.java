package workflow.engine.task.tasks.jsoncreate;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;
import workflow.engine.task.tasks.jsoncreate.*;

class JsonCreateTaskTest {
    @Test
    void mapsValue() {
        Map<String, Object> value = Map.of("text", "example text");

        JsonCreateTaskInput input = new JsonCreateTaskInputMapper().map(Map.of("value", value));

        assertEquals(value, input.getValue());
    }

    @Test
    void createsJson() throws Exception {
        Map<String, Object> value = Map.of(
                "text", "example text",
                "numbers", List.of(1, 2, 3)
        );

        TaskAttemptResult<JsonCreateTaskOutput> result = new JsonCreateTaskAttemptExecutor(new ObjectMapper()).execute(new JsonCreateTaskInput(value), new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1"));

        assertTrue(result.isSuccess());
        assertEquals(value, new ObjectMapper().readValue(result.getOutput().getJson(), Map.class));
    }

    @Test
    void outputMapperMapsJson() {
        assertEquals(Map.of("json", "{\"text\":\"example text\"}"), new JsonCreateTaskOutputMapper().map(new JsonCreateTaskOutput("{\"text\":\"example text\"}")));
    }

    @Test
    void rejectsMissingValue() {
        assertThrows(IllegalArgumentException.class, () -> new JsonCreateTaskInputMapper().map(Map.of()));
    }
}