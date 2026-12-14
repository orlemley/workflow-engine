package workflow.web.persistence.space;

public class SpaceStorageException extends RuntimeException {
    public SpaceStorageException(String message, Throwable exception) {
        super(message, exception);
    }
}