package workflow.web.exceptions.notfound;

public class SpaceNotFoundException extends RuntimeException {
    public SpaceNotFoundException(String spaceId) {
        super("Space '" + spaceId + "' does not exist");
    }
}