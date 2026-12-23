package workflow.web.dto.user;

import java.util.UUID;

public class UserResponse {
    public UUID userId;
    public String userName;
    public String userTag;
    public String defaultSpaceId;

    public UserResponse(UUID userId, String userName, String userTag, String defaultSpaceId) {
        this.userId = userId;
        this.userName = userName;
        this.userTag = userTag;
        this.defaultSpaceId = defaultSpaceId;
    }
}