package workflow.engine.task.tasks.readfile;

import java.util.Map;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;

import workflow.engine.execution.*;

public class ReadFileTaskFailureClassifier implements TaskFailureClassifier<ReadFileTaskInput> {
    @Override
    public TaskFailure classify(ReadFileTaskInput input, Throwable error, TaskExecutionContext context) {
        Map<String, Object> details = Map.of(
                "path", input.getPath().toString()
        );

        if (error instanceof NoSuchFileException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.NON_RETRYABLE,
                    "FILE_NOT_FOUND",
                    "Input file does not exist",
                    error.getClass().getName(),
                    details
            );
        } else if (error instanceof AccessDeniedException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.NON_RETRYABLE,
                    "FILE_ACCESS_DENIED",
                    "Access to input file was denied",
                    error.getClass().getName(),
                    details
            );
        } else if (error instanceof java.io.IOException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.UNKNOWN,
                    "FILE_READ_IO_ERROR",
                    "Input file could not be read",
                    error.getClass().getName(),
                    details
            );
        } else {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.UNKNOWN,
                    "UNCLASSIFIED_FILE_READ_ERROR",
                    "File read task failed",
                    error.getClass().getName(),
                    details
            );
        }
    }
}