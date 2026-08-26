package workflow.engine.state.database.json;

import workflow.engine.execution.Retryability;
import workflow.engine.execution.TaskFailurePhase;
import workflow.engine.execution.TaskFailureType;

import java.util.Map;

public class TaskFailureJson {
    public TaskFailureType type;
    public TaskFailurePhase phase;
    public Retryability retryability;
    public String code;
    public String message;
    public String exception_type;
    public Map<String, Object> details;

    public TaskFailureJson(TaskFailureType type, TaskFailurePhase phase, Retryability retryability, String code, String message, String exception_type, Map<String, Object> details) {
        this.type = type;
        this.phase = phase;
        this.retryability = retryability;
        this.code = code;
        this.message = message;
        this.exception_type = exception_type;
        this.details = details;
    }

    public TaskFailureJson() {}
}