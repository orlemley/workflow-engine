package workflow.web.exceptions;

public class UnknownApplicationModeException extends RuntimeException {
    public UnknownApplicationModeException(String profilesActive) {
        super("Unknown application mode: " + profilesActive);
    }
}