package workflow.web.persistence.space;

public class Space {
    private final String spaceId;
    private final String spaceName;
    private final long version;

    public Space(String spaceId, String spaceName, long version) {
        if (spaceId == null || spaceId.isBlank()) {
            throw new IllegalArgumentException("Space id cannot be null or blank");
        }

        if (spaceName == null || spaceName.isBlank()) {
            throw new IllegalArgumentException("Space name cannot be null or blank");
        }

        if (version < 1) {
            throw new IllegalArgumentException("Version cannot be less than 1");
        }

        this.spaceId = spaceId;
        this.spaceName = spaceName;
        this.version = version;
    }

    public String getSpaceId() {
        return spaceId;
    }

    public String getSpaceName() {
        return spaceName;
    }

    public long getVersion() {
        return version;
    }
}