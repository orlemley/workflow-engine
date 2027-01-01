package workflow.engine.task.tasks.httprequest;

import org.apache.hc.client5.http.ClientProtocolException;
import org.apache.hc.core5.http.ConnectionClosedException;
import org.apache.hc.core5.http.ConnectionRequestTimeoutException;
import org.apache.hc.core5.http.NoHttpResponseException;
import workflow.engine.execution.*;

import javax.net.ssl.SSLException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Map;

public class HttpRequestTaskFailureClassifier implements TaskFailureClassifier<HttpRequestTaskInput> {
    @Override
    public TaskFailure classify(HttpRequestTaskInput input, Throwable error, TaskExecutionContext context) {
        Retryability retryability;

        if (
                error instanceof ConnectException
                || error instanceof SocketException
                || error instanceof SocketTimeoutException
                || error instanceof ConnectionRequestTimeoutException
                || error instanceof NoHttpResponseException
                || error instanceof ConnectionClosedException
                || error instanceof UnknownHostException
        ) {
            retryability = Retryability.RETRYABLE;
        } else if (
                error instanceof IllegalArgumentException
                || error instanceof HttpTaskPolicyException
        ) {
            retryability = Retryability.NON_RETRYABLE;
        } else if (
                error instanceof SSLException
                || error instanceof ClientProtocolException
        ) {
            retryability = Retryability.NON_RETRYABLE;
        } else {
            retryability = Retryability.UNKNOWN;
        }

        String code;
        String message;

        if (error instanceof HttpTaskPolicyException) {
            code = "HTTP_TASK_POLICY_VIOLATION";
            message = "Http task policy violated: " + error.getMessage();
        } else {
            code = "HTTP_REQUEST_FAILED";
            message = "HTTP request failed: " + error.getMessage();
        }

        return new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                retryability,
                code,
                message,
                error.getClass().getName(),
                Map.of(
                        "method", input.getMethod().name(),
                        "url", input.getUrl().toString()
                )
        );
    }
}