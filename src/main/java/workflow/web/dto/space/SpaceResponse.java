package workflow.web.dto.space;

public class SpaceResponse {
    public String spaceId;
    public String spaceName;
    public long version;

    public SpaceResponse(String spaceId, String spaceName, long version) {
        this.spaceId = spaceId;
        this.spaceName = spaceName;
        this.version = version;
    }
}