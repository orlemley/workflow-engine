package workflow.web.persistence.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.UUID;

public class UserSpaceRoleIds {
    private final UUID userId;
    private final String spaceId;
    private final SpaceRole spaceRole;

    public UserSpaceRoleIds(UUID userId, String spaceId, SpaceRole spaceRole) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        if (spaceId == null || spaceId.isBlank()) {
            throw new IllegalArgumentException("Space id cannot be null or blank");
        }

        if (spaceRole == null) {
            throw new IllegalArgumentException("Space role cannot be null");
        }

        this.userId = userId;
        this.spaceId = spaceId;
        this.spaceRole = spaceRole;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getSpaceId() {
        return spaceId;
    }

    public SpaceRole getSpaceRole() {
        return spaceRole;
    }
}