package workflow.web.persistence.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.List;
import java.util.UUID;

public class UserSpaceRoles {
    private final UUID userId;
    private final String userName;
    private final List<SpaceRole> spaceRoles;

    public UserSpaceRoles(UUID userId, String userName, List<SpaceRole> spaceRoles) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("User name cannot be null or blank");
        }

        if (spaceRoles == null) {
            throw new IllegalArgumentException("Space roles list cannot be null");
        }

        for (SpaceRole spaceRole : spaceRoles) {
            if (spaceRole == null) {
                throw new IllegalArgumentException("Space role cannot be null");
            }
        }

        this.userId = userId;
        this.userName = userName;
        this.spaceRoles = spaceRoles;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public List<SpaceRole> getSpaceRoles() {
        return spaceRoles;
    }
}