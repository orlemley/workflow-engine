package workflow.engine.task.tasks.httprequest;

import workflow.engine.execution.*;

import java.util.Map;

public class HttpRequestTaskFailureClassifier implements TaskFailureClassifier<HttpRequestTaskInput> {
    @Override
    public TaskFailure classify(HttpRequestTaskInput input, Throwable error, TaskExecutionContext context) {
        Retryability retryability;

        if (
                error instanceof java.net.http.HttpTimeoutException
                || error instanceof java.net.ConnectException
                || error instanceof java.net.SocketException
        ) {
            retryability = Retryability.RETRYABLE;
        } else if (error instanceof IllegalArgumentException) {
            retryability = Retryability.NON_RETRYABLE;
        } else if (error instanceof javax.net.ssl.SSLException) {
            retryability = Retryability.NON_RETRYABLE;
        } else {
            retryability = Retryability.UNKNOWN;
        }

        return new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                retryability,
                "HTTP_REQUEST_FAILED",
                "HTTP request failed: " + error.getMessage(),
                error.getClass().getName(),
                Map.of(
                        "method", input.getMethod().name(),
                        "url", input.getUrl().toString()
                )
        );
    }
}