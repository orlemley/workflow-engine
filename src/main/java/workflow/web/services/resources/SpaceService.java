package workflow.web.services.resources;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import workflow.web.dto.space.*;
import workflow.web.exceptions.AuthorizationDeclinedException;
import workflow.web.exceptions.notfound.SpaceNotFoundException;
import workflow.web.exceptions.versionconflict.SpaceVersionConflictException;
import workflow.web.mappers.SpaceMapper;
import workflow.web.persistence.UpdateStatus;
import workflow.web.persistence.authorization.SpacePermission;
import workflow.web.persistence.authorization.SpaceRole;
import workflow.web.persistence.space.Space;
import workflow.web.persistence.space.SpaceRepository;
import workflow.web.persistence.space.SpaceUpdateResult;
import workflow.web.persistence.space.UserSpaceRoles;
import workflow.web.security.CurrentUserProvider;
import workflow.web.services.users.AuthorizationService;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SpaceService {
    private final SpaceRepository spaceRepository;
    private final AuthorizationService authorizationService;
    private final CurrentUserProvider currentUserProvider;
    private final SpaceMapper spaceMapper;

    public SpaceService(SpaceRepository spaceRepository, AuthorizationService authorizationService, CurrentUserProvider currentUserProvider, SpaceMapper spaceMapper) {
        if (spaceRepository == null) {
            throw new IllegalArgumentException("Space repository cannot be null");
        }

        if (authorizationService == null) {
            throw new IllegalArgumentException("Authorization service cannot be null");
        }

        if (currentUserProvider == null) {
            throw new IllegalArgumentException("Current user provider cannot be null");
        }

        if (spaceMapper == null) {
            throw new IllegalArgumentException("Space mapper cannot be null");
        }

        this.spaceRepository = spaceRepository;
        this.authorizationService = authorizationService;
        this.currentUserProvider = currentUserProvider;
        this.spaceMapper = spaceMapper;
    }

    public SpaceResponse getSpace(String spaceId) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ))) {
            throw new SpaceNotFoundException(spaceId);
        }

        Optional<Space> optionalSpace = spaceRepository.findSpace(spaceId);

        if (optionalSpace.isEmpty()) {
            throw new SpaceNotFoundException(spaceId);
        }

        Space space = optionalSpace.get();

        return spaceMapper.convertToSpaceResponse(space);
    }

    @Transactional
    public SpaceResponse createSpace(CreateSpaceRequest createSpaceRequest) {
        Space space = spaceRepository.createSpace(createSpaceRequest);

        spaceRepository.createUserSpaceRole(new CreateUserSpaceRoleRequest(currentUserProvider.getCurrentUser().getUserId(), space.getSpaceId(), SpaceRole.OWNER));

        return spaceMapper.convertToSpaceResponse(space);
    }

    public SpaceResponse updateSpace(String spaceId, UpdateSpaceRequest updateSpaceRequest) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.EDIT))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to edit this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        SpaceUpdateResult spaceUpdateResult = spaceRepository.updateSpace(spaceId, updateSpaceRequest);
        UpdateStatus updateStatus = spaceUpdateResult.getUpdateStatus();

        switch (updateStatus) {
            case UPDATED:
                return spaceMapper.convertToSpaceResponse(spaceUpdateResult.getSpace());
            case NOT_FOUND:
                throw new SpaceNotFoundException(spaceId);
            case VERSION_CONFLICT:
                throw new SpaceVersionConflictException(spaceId, updateSpaceRequest.expectedVersion);
            default:
                throw new IllegalStateException("Unrecognized update status: " + updateStatus);
        }
    }

    public boolean deleteSpace(String spaceId) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.DELETE))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to delete this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        boolean deleted = spaceRepository.deleteSpace(spaceId);

        return deleted;
    }

    public List<UserSpaceRolesResponse> getSpaceRoles(String spaceId) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        List<UserSpaceRoles> usersSpaceRoles = spaceRepository.getSpaceRoles(spaceId);

        return usersSpaceRoles.stream()
                .map(spaceMapper::convertToUserSpaceRolesResponse)
                .toList();
    }
}