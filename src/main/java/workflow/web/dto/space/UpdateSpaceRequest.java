package workflow.web.dto.space;

public class UpdateSpaceRequest {
    public String spaceName;
    public long expectedVersion;

    public UpdateSpaceRequest(String spaceName, long expectedVersion) {
        this.spaceName = spaceName;
        this.expectedVersion = expectedVersion;
    }
}