package workflow.engine.task.tasks.httprequest;

public class HttpTaskPolicyException extends RuntimeException {
    public HttpTaskPolicyException(String message) {
        super(message);
    }
}