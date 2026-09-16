package workflow.engine.task.tasks.writefile;

import java.util.Map;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;

import workflow.engine.execution.*;
import workflow.engine.task.tasks.NonRetryableTaskException;

public class WriteFileTaskFailureClassifier implements TaskFailureClassifier<WriteFileTaskInput> {
    @Override
    public TaskFailure classify(WriteFileTaskInput input, Throwable error, TaskExecutionContext context) {
        Map<String, Object> details = Map.of(
                "path", input.getPath().toString(),
                "mode", input.getMode().name()
        );

        if (error instanceof NonRetryableTaskException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.NON_RETRYABLE,
                    "WRITE_FILE_IDEMPOTENCY_ERROR",
                    error.getMessage(),
                    error.getClass().getName(),
                    Map.of()
            );
        } else if (error instanceof AccessDeniedException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.NON_RETRYABLE,
                    "FILE_ACCESS_DENIED",
                    "Access to the output file was denied",
                    error.getClass().getName(),
                    details
            );
        } else if (error instanceof FileSystemException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.UNKNOWN,
                    "FILE_SYSTEM_ERROR",
                    "The file system rejected the write",
                    error.getClass().getName(),
                    details
            );
        } else {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.UNKNOWN,
                    "UNCLASSIFIED_FILE_WRITE_ERROR",
                    "File write task failed",
                    error.getClass().getName(),
                    details
            );
        }
    }
}