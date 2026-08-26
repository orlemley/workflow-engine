package workflow.engine.state.database;

public class ExecutionStateStorageException extends RuntimeException {
    public ExecutionStateStorageException(String message, Throwable exception) {
        super(message, exception);
    }
}