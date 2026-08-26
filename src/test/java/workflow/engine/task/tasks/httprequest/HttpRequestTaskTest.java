package workflow.engine.task.tasks.httprequest;

import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import workflow.engine.task.tasks.httprequest.*;

import static org.junit.jupiter.api.Assertions.*;

class HttpRequestTaskTest {
    @Test
    void mapsResolvedInput() {
        HttpRequestTaskInput input = new HttpRequestTaskInputMapper().map(
                Map.of(
                        "method", "post",
                        "url", "https://example.com",
                        "headers", Map.of("Content-Type", "application/json"),
                        "body", "example body",
                        "timeoutMs", 5000
                ));

        assertEquals(HttpMethod.POST, input.getMethod());
        assertEquals(URI.create("https://example.com"), input.getUrl());
        assertEquals(Map.of("Content-Type", "application/json"), input.getHeaders());
        assertEquals("example body", input.getBody());
        assertEquals(5000, input.getTimeoutMs());
    }

    @Test
    void mapsOptionalInputDefaults() {
        HttpRequestTaskInput input = new HttpRequestTaskInputMapper().map(
                Map.of(
                        "method", "GET",
                        "url", "https://example.com")
                );

        assertEquals(Map.of(), input.getHeaders());
        assertNull(input.getBody());
        assertEquals(10000, input.getTimeoutMs());
    }

    @Test
    void outputMapperMapsAllFields() {
        Map<String, Object> mappedOutput = new HttpRequestTaskOutputMapper().map(new HttpRequestTaskOutput(200, "example body", Map.of("Content-Type", "text/plain")));

        assertEquals(
                Map.of(
                        "statusCode", 200,
                        "body", "example body",
                        "headers", Map.of("Content-Type", "text/plain")
                ),
                mappedOutput
        );
    }

    @Test
    void rejectsIllegalMethodString() {
        assertThrows(IllegalArgumentException.class, () -> new HttpRequestTaskInputMapper().map(Map.of("method", "CONNECT", "url", "https://example.com")));
    }
}