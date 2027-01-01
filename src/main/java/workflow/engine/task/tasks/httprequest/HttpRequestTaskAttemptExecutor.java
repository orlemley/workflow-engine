package workflow.engine.task.tasks.httprequest;

import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

import java.util.*;

public class HttpRequestTaskAttemptExecutor implements TaskAttemptExecutor<HttpRequestTaskInput, HttpRequestTaskOutput> {
    private final CloseableHttpClient httpClient;
    private final HttpTaskPolicyEnforcer httpTaskPolicyEnforcer;

    public HttpRequestTaskAttemptExecutor(CloseableHttpClient httpClient, HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        if (httpClient == null) {
            throw new IllegalArgumentException("Http client cannot be null");
        }

        if (httpTaskPolicyEnforcer == null) {
            throw new IllegalArgumentException("Http task policy enforcer cannot be null");
        }

        this.httpClient = httpClient;
        this.httpTaskPolicyEnforcer = httpTaskPolicyEnforcer;
    }

    @Override
    public TaskAttemptResult<HttpRequestTaskOutput> execute(HttpRequestTaskInput input, TaskExecutionContext context) {
        try {
            httpTaskPolicyEnforcer.authorizeRequest(input.getUrl());

            HttpUriRequestBase request = new HttpUriRequestBase(
                    input.getMethod().name(),
                    input.getUrl()
            );

            Timeout timeout = Timeout.ofMilliseconds(input.getTimeoutMs());

            request.setConfig(
                    RequestConfig.custom()
                            .setConnectionRequestTimeout(timeout)
                            .setConnectTimeout(timeout)
                            .setResponseTimeout(timeout)
                            .build()
            );

            for (Map.Entry<String, String> header : input.getHeaders().entrySet()) {
                request.addHeader(header.getKey(), header.getValue());
            }

            // This will overwrite user provided Idempotency-Key headers
            request.removeHeaders("Idempotency-Key");
            request.setHeader("Idempotency-Key", context.getIdempotencyKey());

            if (input.getBody() != null) {
                request.setEntity(new StringEntity(input.getBody(), (ContentType) null));
            }

            return httpClient.execute(request, response -> {
                Map<String, List<String>> responseHeaders = new LinkedHashMap<>();

                for (Header header : response.getHeaders()) {
                    responseHeaders.computeIfAbsent(header.getName().toLowerCase(Locale.ROOT), key -> new ArrayList<>()).add(header.getValue());
                }

                Map<String, String> stringHeaders = new LinkedHashMap<>();

                for (Map.Entry<String, List<String>> entry : responseHeaders.entrySet()) {
                    String name = entry.getKey();
                    List<String> values = entry.getValue();

                    String valuesString = String.join(",", values);

                    stringHeaders.put(name, valuesString);
                }

                HttpEntity responseEntity = response.getEntity();

                String body = responseEntity == null ? "" : EntityUtils.toString(responseEntity);

                return TaskAttemptResult.success(new HttpRequestTaskOutput(response.getCode(), body, stringHeaders));
            });
        } catch (Exception exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}