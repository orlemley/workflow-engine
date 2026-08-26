package workflow.engine.task.tasks.jsonextract;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;
import workflow.engine.task.tasks.jsonextract.*;

class JsonExtractTaskTest {
    @Test
    void mapsResolvedInput() {
        JsonExtractTaskInput input = new JsonExtractTaskInputMapper().map(Map.of("json", "{\"text\":\"example text\"}", "path", "text"));

        assertEquals("{\"text\":\"example text\"}", input.getJson());
        assertEquals("text", input.getPath());
    }

    @Test
    void extractsValue() {
        TaskAttemptResult<JsonExtractTaskOutput> result = new JsonExtractTaskAttemptExecutor(new ObjectMapper()).execute(new JsonExtractTaskInput("{\"text\":\"example text\"}", "text"), new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1"));

        assertTrue(result.isSuccess());
        assertEquals("example text", result.getOutput().getValue());
    }

    @Test
    void failsForMissingField() {
        TaskAttemptResult<JsonExtractTaskOutput> result = new JsonExtractTaskAttemptExecutor(new ObjectMapper()).execute(new JsonExtractTaskInput("{\"message\":\"example message\"}", "missing"), new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1"));

        assertFalse(result.isSuccess());
        assertNotNull(result.getError());
    }

    @Test
    void outputMapperMapsValue() {
        assertEquals(Map.of("value", "example value"), new JsonExtractTaskOutputMapper().map(new JsonExtractTaskOutput("example value")));
    }
}