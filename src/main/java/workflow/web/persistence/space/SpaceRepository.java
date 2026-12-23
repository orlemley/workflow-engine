package workflow.web.persistence.space;

import workflow.web.dto.space.CreateSpaceRequest;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.dto.space.UpdateSpaceRequest;
import workflow.web.persistence.authorization.SpaceRole;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpaceRepository {
    Optional<Space> findSpace(
            String spaceId
    );

    Space createSpace(
            CreateSpaceRequest createSpaceRequest
    );

    UserSpaceRoleIds createUserSpaceRole(
            String spaceId,
            CreateUserSpaceRoleRequest createUserSpaceRoleRequest
    );

    SpaceUpdateResult updateSpace(
            String spaceId,
            UpdateSpaceRequest updateSpaceRequest
    );

    boolean deleteSpace(
            String spaceId
    );

    List<UserSpaceRoles> getSpaceRoles(
            String spaceId
    );

    boolean hasSpaceRole(
            UUID userId,
            String spaceId,
            SpaceRole spaceRole
    );
}