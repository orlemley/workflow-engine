package workflow.web.persistence.authorization;

public class AuthorizationStorageException extends RuntimeException {
    public AuthorizationStorageException(String message, Throwable exception) {
        super(message, exception);
    }
}