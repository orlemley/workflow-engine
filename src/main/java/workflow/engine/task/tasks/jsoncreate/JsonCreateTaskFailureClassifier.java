package workflow.engine.task.tasks.jsoncreate;

import com.fasterxml.jackson.core.JsonProcessingException;
import workflow.engine.execution.*;

public class JsonCreateTaskFailureClassifier implements TaskFailureClassifier<JsonCreateTaskInput> {
    @Override
    public TaskFailure classify(JsonCreateTaskInput input, Throwable error, TaskExecutionContext context) {
        Retryability retryability;

        if (error instanceof JsonProcessingException || error instanceof IllegalArgumentException) {
            retryability = Retryability.NON_RETRYABLE;
        } else {
            retryability = Retryability.UNKNOWN;
        }

        return new TaskFailure(TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                retryability,
                "JSON_CREATE_FAILED",
                "JSON create task '" + context.getTaskId() + "' failed",
                error.getClass().getName(),
                null
        );
    }
}