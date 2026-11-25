package workflow.web.persistence.user;

public class UserStorageException extends RuntimeException {
    public UserStorageException(String message, Throwable exception) {
        super(message, exception);
    }
}