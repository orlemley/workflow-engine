package workflow.engine.task.tasks.httprequest;

import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.apache.hc.core5.util.Timeout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HttpRequestTaskAttemptExecutorTest {
    private CloseableHttpClient httpClient;
    private TaskExecutionContext context;

    @BeforeEach
    void setUp() {
        httpClient = mock(CloseableHttpClient.class);
        context = new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "idempotency-key-1");
    }

    @Test
    void sendsRequestAndMapsResponse() throws Exception {
        HttpRequestTaskInput input = new HttpRequestTaskInput(
                HttpMethod.POST,
                URI.create("https://example.com/request"),
                Map.of("Content-Type", "application/json", "Idempotency-Key", "user-key"),
                "{\"value\":1}",
                5000
        );

        HttpRequestTaskAttemptExecutor executor = new HttpRequestTaskAttemptExecutor(httpClient, new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb()));

        when(httpClient.execute(any(ClassicHttpRequest.class), any(HttpClientResponseHandler.class))).thenAnswer(invocation -> {
            HttpUriRequestBase request = invocation.getArgument(0);
            HttpClientResponseHandler<?> responseHandler = invocation.getArgument(1);

            assertEquals("POST", request.getMethod());
            assertEquals(input.getUrl(), request.getUri());
            assertEquals(input.getBody(), EntityUtils.toString(request.getEntity()));
            assertEquals("application/json", request.getFirstHeader("Content-Type").getValue());
            assertEquals(1, request.getHeaders("Idempotency-Key").length);
            assertEquals(context.getIdempotencyKey(), request.getFirstHeader("Idempotency-Key").getValue());
            assertEquals(Timeout.ofMilliseconds(5000), request.getConfig().getConnectionRequestTimeout());
            assertEquals(Timeout.ofMilliseconds(5000), request.getConfig().getConnectTimeout());
            assertEquals(Timeout.ofMilliseconds(5000), request.getConfig().getResponseTimeout());

            BasicClassicHttpResponse response = new BasicClassicHttpResponse(503);
            response.setEntity(new StringEntity("example body"));
            response.addHeader("X-Example", "first");
            response.addHeader("x-example", "second");

            return responseHandler.handleResponse(response);
        });

        TaskAttemptResult<HttpRequestTaskOutput> result = executor.execute(input, context);

        assertTrue(result.isSuccess());
        assertEquals(503, result.getOutput().getStatusCode());
        assertEquals("example body", result.getOutput().getBody());
        assertEquals(Map.of("x-example", "first,second"), result.getOutput().getHeaders());
    }

    @Test
    void doesNotSendDeniedRequests() {
        HttpRequestTaskInput input = new HttpRequestTaskInput(HttpMethod.GET, URI.create("http://127.0.0.1"), Map.of(), null, 5000);
        HttpRequestTaskAttemptExecutor executor = new HttpRequestTaskAttemptExecutor(httpClient, new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb()));

        TaskAttemptResult<HttpRequestTaskOutput> result = executor.execute(input, context);

        assertFalse(result.isSuccess());
        assertInstanceOf(HttpTaskPolicyException.class, result.getError());
        verifyNoInteractions(httpClient);
    }

    @Test
    void preservesRequestFailures() throws Exception {
        HttpRequestTaskInput input = new HttpRequestTaskInput(HttpMethod.GET, URI.create("https://example.com"), Map.of(), null, 5000);
        SocketTimeoutException exception = new SocketTimeoutException("Response timed out");
        HttpRequestTaskAttemptExecutor executor = new HttpRequestTaskAttemptExecutor(httpClient, new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb()));

        when(httpClient.execute(any(ClassicHttpRequest.class), any(HttpClientResponseHandler.class))).thenThrow(exception);

        TaskAttemptResult<HttpRequestTaskOutput> result = executor.execute(input, context);

        assertFalse(result.isSuccess());
        assertSame(exception, result.getError());
    }
}