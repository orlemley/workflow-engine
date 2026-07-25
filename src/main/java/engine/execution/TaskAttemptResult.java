package engine.execution;

import java.util.Map;

public class TaskAttemptResult<O> {
    private final boolean success;
    private final O output;
    private final Throwable error;

    public TaskAttemptResult(boolean success, O output, Throwable error) {
            if (error != null && success) {
                throw new IllegalArgumentException("Successful result cannot contain an error");
            }

            if (output == null && success) {
                throw new IllegalArgumentException("Output cannot be null when task attempt is success");
            }

            if (error == null && !(success)) {
                throw new IllegalArgumentException("Failed result must contain an error");
            }

            this.success = success;
            this.output = output;
            this.error = error;
    }

    public static <O> TaskAttemptResult<O> success(O output) {
        return new TaskAttemptResult<O>(true, output, null);
    }

    public static <O> TaskAttemptResult<O> failure(Throwable error) {
        return new TaskAttemptResult<O>(false, null, error);
    }

    public boolean isSuccess() {
        return success;
    }

    public O getOutput() {
        return output;
    }

    public Throwable getError() {
        return error;
    }
}