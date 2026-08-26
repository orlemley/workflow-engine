package workflow.engine.task.tasks.jsonextract;

import com.fasterxml.jackson.core.JsonProcessingException;
import workflow.engine.execution.*;

public class JsonExtractTaskFailureClassifier implements TaskFailureClassifier<JsonExtractTaskInput> {
    @Override
    public TaskFailure classify(JsonExtractTaskInput input, Throwable error, TaskExecutionContext context) {
        Retryability retryability;

        if (error instanceof JsonProcessingException || error instanceof IllegalArgumentException) {
            retryability = Retryability.NON_RETRYABLE;
        } else {
            retryability = Retryability.UNKNOWN;
        }

        return new TaskFailure(TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                retryability,
                "JSON_EXTRACT_FAILED",
                "JSON extract task '" + context.getTaskId() + "' failed",
                error.getClass().getName(),
                null
        );
    }
}