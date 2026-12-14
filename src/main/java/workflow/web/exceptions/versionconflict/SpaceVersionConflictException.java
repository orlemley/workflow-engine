package workflow.web.exceptions.versionconflict;

public class SpaceVersionConflictException extends RuntimeException {
    public SpaceVersionConflictException(String spaceId, long expectedVersion) {
        super("Space '" + spaceId + "' could not be updated at version " + expectedVersion);
    }
}