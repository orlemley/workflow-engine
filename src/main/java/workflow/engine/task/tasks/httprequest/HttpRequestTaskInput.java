package workflow.engine.task.tasks.httprequest;

import java.net.URI;
import java.util.Map;
import java.util.Objects;

public class HttpRequestTaskInput {
    private final HttpMethod method;
    private final URI url;
    private final Map<String, String> headers;
    private final String body;
    private final int timeoutMs;

    public HttpRequestTaskInput(HttpMethod method, URI url, Map<String, String> headers, String body, int timeoutMs) {
        if (method == null) {
            throw new IllegalArgumentException("Method cannot be null");
        }

        if (url == null) {
            throw new IllegalArgumentException("Url cannot be null");
        }

        if (timeoutMs < 0) {
            throw new IllegalArgumentException("HTTP request timeout milliseconds cannot be less than 0");
        }

        this.method = Objects.requireNonNull(method);
        this.url = Objects.requireNonNull(url);
        this.headers = Map.copyOf(headers);
        this.body = body;
        this.timeoutMs = timeoutMs;
    }

    public HttpMethod getMethod() {
        return method;
    }

    public URI getUrl() {
        return url;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public String getBody() {
        return body;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }
}