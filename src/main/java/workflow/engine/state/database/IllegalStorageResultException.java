package workflow.engine.state.database;

public class IllegalStorageResultException extends RuntimeException {
    public IllegalStorageResultException(String message) {
        super(message);
    }
}