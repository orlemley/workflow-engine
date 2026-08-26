package workflow.engine.execution;

import org.junit.jupiter.api.Test;
import workflow.engine.execution.*;

import static org.junit.jupiter.api.Assertions.*;

class DefaultTaskFailureClassifierTest {
    private final DefaultTaskFailureClassifier<Object> taskFailureClassifier = new DefaultTaskFailureClassifier<>();

    @Test
    void classifiesTaskExecutionFailureAsRetryable() {
        RuntimeException exception = new RuntimeException("Task failed");

        TaskFailure taskFailure = taskFailureClassifier.classify(new Object(), exception, null);

        assertEquals(TaskFailureType.TASK, taskFailure.getType());
        assertEquals(TaskFailurePhase.TASK_EXECUTION, taskFailure.getPhase());
        assertEquals(Retryability.UNKNOWN, taskFailure.getRetryability());
    }
}