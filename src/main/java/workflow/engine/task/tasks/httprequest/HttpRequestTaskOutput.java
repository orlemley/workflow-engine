package workflow.engine.task.tasks.httprequest;

import java.util.Map;

public class HttpRequestTaskOutput {
    private final int statusCode;
    private final String body;
    private final Map<String, String> headers;

    public HttpRequestTaskOutput(int statusCode, String body, Map<String, String> headers) {
        this.statusCode = statusCode;
        this.body = body;
        this.headers = Map.copyOf(headers);
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getBody() {
        return body;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }
}