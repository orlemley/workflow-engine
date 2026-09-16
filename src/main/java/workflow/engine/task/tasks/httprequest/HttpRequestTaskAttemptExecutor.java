package workflow.engine.task.tasks.httprequest;

import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HttpRequestTaskAttemptExecutor implements TaskAttemptExecutor<HttpRequestTaskInput, HttpRequestTaskOutput> {
    private final HttpClient httpClient;

    public HttpRequestTaskAttemptExecutor(HttpClient httpClient) {
        if (httpClient == null) {
            throw new IllegalArgumentException("Http client cannot be null");
        }

        this.httpClient = httpClient;
    }

    @Override
    public TaskAttemptResult<HttpRequestTaskOutput> execute(HttpRequestTaskInput input, TaskExecutionContext context) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(input.getUrl())
                    .timeout(Duration.ofMillis(input.getTimeoutMs()));

            for (Map.Entry<String, String> header : input.getHeaders().entrySet()) {
                builder.header(header.getKey(), header.getValue());
            }

            // This will overwrite user provided Idempotency-Key headers
            builder.setHeader("Idempotency-Key", context.getIdempotencyKey());

            HttpRequest.BodyPublisher bodyPublisher = input.getBody() == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(input.getBody());

            builder.method(input.getMethod().name(), bodyPublisher);

            HttpRequest request = builder.build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            Map<String, List<String>> responseHeaders = response.headers().map();

            Map<String, String> stringHeaders = new LinkedHashMap<>();

            for (Map.Entry<String, List<String>> entry : responseHeaders.entrySet()) {
                String name = entry.getKey();
                List<String> values = entry.getValue();

                String valuesString = String.join(",", values);

                stringHeaders.put(name, valuesString);
            }

            return TaskAttemptResult.success(new HttpRequestTaskOutput(response.statusCode(), response.body(), stringHeaders));
        } catch (Exception exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}