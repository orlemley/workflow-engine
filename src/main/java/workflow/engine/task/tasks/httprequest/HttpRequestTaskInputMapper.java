package workflow.engine.task.tasks.httprequest;

import workflow.engine.execution.TaskInputMapper;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;

public class HttpRequestTaskInputMapper implements TaskInputMapper<HttpRequestTaskInput> {
    @Override
    public HttpRequestTaskInput map(Map<String, Object> resolvedInput) {
        if (resolvedInput == null) {
            throw new IllegalArgumentException("Resolved input cannot be null");
        }

        Object rawMethod = resolvedInput.get("method");
        Object rawUrl = resolvedInput.get("url");
        Object rawHeaders = resolvedInput.get("headers");
        Object rawBody = resolvedInput.get("body");
        Object rawTimeoutMs = resolvedInput.get("timeoutMs");

        if (!(rawMethod instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'method' must be a string");
        }

        if (!(rawUrl instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'url' must be a string");
        }

        HttpMethod method;

        try {
            method = HttpMethod.valueOf(((String) rawMethod).toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Resolved input 'method' contains an unrecognized HTTP method: " + rawMethod);
        }

        URI url;

        try {
            url = new URI((String) rawUrl);
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("Resolved input 'url' is not a valid URI: " + rawUrl, exception);
        }

        Map<String, String> headers = new LinkedHashMap<>();

        if (rawHeaders != null) {
            if (!(rawHeaders instanceof Map<?, ?> rawHeadersMap)) {
                throw new IllegalArgumentException("Resolved input 'headers' must be an object");
            }

            for (Map.Entry<?, ?> entry : rawHeadersMap.entrySet()) {
                if (!(entry.getKey() instanceof String key)) {
                    throw new IllegalArgumentException("HTTP header names must be strings");
                }

                if (!(entry.getValue() instanceof String value)) {
                    throw new IllegalArgumentException("HTTP header values must be strings");
                }

                headers.put(key, value);
            }
        }

        String body = null;

        if (rawBody != null) {
            if (!(rawBody instanceof String)) {
                throw new IllegalArgumentException("Resolved input 'body' must be a string");
            }

            body = (String) rawBody;
        }

        int timeoutMs = 10_000;

        if (rawTimeoutMs != null) {
            if (!(rawTimeoutMs instanceof Integer)) {
                throw new IllegalArgumentException("Resolved input 'timeoutMs' must be an integer");
            }

            timeoutMs = (Integer) rawTimeoutMs;

            if (timeoutMs <= 0) {
                throw new IllegalArgumentException("Resolved input 'timeoutMs' must be greater than 0");
            }
        }

        return new HttpRequestTaskInput(method, url, headers, body, timeoutMs);
    }
}