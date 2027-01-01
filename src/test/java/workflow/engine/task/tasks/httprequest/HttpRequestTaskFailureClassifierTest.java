package workflow.engine.task.tasks.httprequest;

import org.apache.hc.client5.http.ClientProtocolException;
import org.apache.hc.client5.http.ConnectTimeoutException;
import org.apache.hc.core5.http.ConnectionClosedException;
import org.apache.hc.core5.http.ConnectionRequestTimeoutException;
import org.apache.hc.core5.http.NoHttpResponseException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import workflow.engine.execution.Retryability;
import workflow.engine.execution.TaskFailure;

import javax.net.ssl.SSLException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class HttpRequestTaskFailureClassifierTest {
    @ParameterizedTest
    @MethodSource("failures")
    void classifiesHttpRequestFailures(Throwable error, Retryability retryability, String code) {
        HttpRequestTaskInput input = new HttpRequestTaskInput(HttpMethod.GET, URI.create("https://example.com"), Map.of(), null, 5000);
        HttpRequestTaskFailureClassifier classifier = new HttpRequestTaskFailureClassifier();

        TaskFailure taskFailure = classifier.classify(input, error, null);

        assertEquals(retryability, taskFailure.getRetryability());
        assertEquals(code, taskFailure.getCode());
        assertEquals(error.getClass().getName(), taskFailure.getExceptionType());
        assertTrue(taskFailure.getMessage().contains(error.getMessage()));
        assertEquals(Map.of("method", "GET", "url", "https://example.com"), taskFailure.getDetails());
    }

    private static Stream<Arguments> failures() {
        return Stream.of(
                Arguments.of(new ConnectException("Connection refused"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new SocketException("Connection reset"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new SocketTimeoutException("Response timed out"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new ConnectTimeoutException("Connection timed out"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new ConnectionRequestTimeoutException("Pool timed out"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new NoHttpResponseException("No response"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new ConnectionClosedException("Connection closed"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new UnknownHostException("Lookup failed"), Retryability.RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new IllegalArgumentException("Invalid request"), Retryability.NON_RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new HttpTaskPolicyException("Destination blocked"), Retryability.NON_RETRYABLE, "HTTP_TASK_POLICY_VIOLATION"),
                Arguments.of(new SSLException("Certificate rejected"), Retryability.NON_RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new ClientProtocolException("Invalid response"), Retryability.NON_RETRYABLE, "HTTP_REQUEST_FAILED"),
                Arguments.of(new IllegalStateException("Unexpected failure"), Retryability.UNKNOWN, "HTTP_REQUEST_FAILED")
        );
    }
}