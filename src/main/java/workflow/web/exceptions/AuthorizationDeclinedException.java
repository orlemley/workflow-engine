package workflow.web.exceptions;

public class AuthorizationDeclinedException extends RuntimeException {
    public AuthorizationDeclinedException(String message) {
        super(message);
    }
}