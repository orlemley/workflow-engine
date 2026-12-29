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
import workflow.web.persistence.space.*;
import workflow.web.persistence.user.UserNotFoundException;
import workflow.web.persistence.user.UserRepository;
import workflow.web.security.currentuser.CurrentUserProvider;
import workflow.web.services.users.AuthorizationService;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class SpaceService {
    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final CurrentUserProvider currentUserProvider;
    private final SpaceMapper spaceMapper;

    public SpaceService(SpaceRepository spaceRepository, UserRepository userRepository, AuthorizationService authorizationService, CurrentUserProvider currentUserProvider, SpaceMapper spaceMapper) {
        if (spaceRepository == null) {
            throw new IllegalArgumentException("Space repository cannot be null");
        }

        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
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
        this.userRepository = userRepository;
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

        spaceRepository.createUserSpaceRole(space.getSpaceId(), new CreateUserSpaceRoleRequest(currentUserProvider.getCurrentUser().getUserId(), SpaceRole.OWNER));

        return spaceMapper.convertToSpaceResponse(space);
    }

    public UserSpaceRoleIdsResponse createUserSpaceRole(String spaceId, CreateUserSpaceRoleRequest createUserSpaceRoleRequest) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        SpaceRole requestSpaceRole = createUserSpaceRoleRequest.spaceRole;

        if (requestSpaceRole == SpaceRole.OWNER) {
            throw new AuthorizationDeclinedException("The space role Owner cannot be assigned through normal user space role updates");
        }

        UUID userId = createUserSpaceRoleRequest.userId;

        userRepository.findUserByUserId(userId).orElseThrow(() -> new UserNotFoundException("User with id '" + userId + "' does not exist"));
        spaceRepository.findSpace(spaceId).orElseThrow(() -> new SpaceNotFoundException(spaceId));

        UserSpaceRoleIds userSpaceRoleIds = spaceRepository.createUserSpaceRole(spaceId, createUserSpaceRoleRequest);
        return spaceMapper.convertToUserSpaceRoleIdsResponse(userSpaceRoleIds);
    }

    @Transactional
    public boolean updateUserSpaceRoles(String spaceId, UpdateUserSpaceRolesRequest updateUserSpaceRolesRequest) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        UUID userId = updateUserSpaceRolesRequest.userId;

        userRepository.findUserByUserIdForUpdate(userId);

        List<SpaceRole> spaceRoles = spaceRepository.getRolesForUserSpace(userId, spaceId);

        List<SpaceRole> requestSpaceRoles = updateUserSpaceRolesRequest.spaceRoles;

        if (requestSpaceRoles.contains(SpaceRole.OWNER) && (!(spaceRoles.contains(SpaceRole.OWNER)))) {
            throw new AuthorizationDeclinedException("The space role Owner cannot be assigned through normal user space role updates");
        }

        if (spaceRoles.contains(SpaceRole.OWNER) && !(requestSpaceRoles.contains(SpaceRole.OWNER))) {
            throw new AuthorizationDeclinedException("The space role Owner cannot be removed through normal user space role updates");
        }

        Set<SpaceRole> existingSpaceRoles = new HashSet<>(spaceRoles);
        Set<SpaceRole> updateSpaceRoles = new HashSet<>(updateUserSpaceRolesRequest.spaceRoles);

        Set<SpaceRole> spaceRolesToDelete =
                existingSpaceRoles.stream()
                        .filter(role -> !(updateSpaceRoles.contains(role)))
                        .collect(Collectors.toSet());

        Set<SpaceRole> spaceRolesToAdd =
                updateSpaceRoles.stream()
                        .filter(role -> !(existingSpaceRoles.contains(role)))
                        .collect(Collectors.toSet());

        spaceRepository.deleteUserSpaceRoles(userId, spaceId, spaceRolesToDelete);
        spaceRepository.addUserSpaceRoles(userId, spaceId, spaceRolesToAdd);

        return true;
    }

    @Transactional
    public UserSpaceRoleIdsResponse transferSpaceOwnership(String spaceId, TransferOwnershipRequest transferOwnershipRequest) {
        UUID currentUserId = currentUserProvider.getCurrentUser().getUserId();

        userRepository.findUserByUserIdForUpdate(currentUserId);

        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.TRANSFER_OWNERSHIP))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to transfer ownership of this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        UUID recipientUserId = transferOwnershipRequest.recipientUserId;

        List<SpaceRole> requesterSpaceRoles = spaceRepository.getRolesForUserSpace(currentUserId, spaceId);

        if (!(requesterSpaceRoles.contains(SpaceRole.OWNER))) {
            throw new IllegalStateException("User trying to transfer space ownership has TRANSFER_OWNERSHIP permission but not OWNER role");
        }

        boolean deleted = spaceRepository.deleteUserSpaceRole(spaceId, new DeleteUserSpaceRoleRequest(currentUserId, SpaceRole.OWNER));

        if (!(deleted)) {
            throw new IllegalStateException("User has OWNER space role but OWNER role could not be deleted for that user");
        }

        UserSpaceRoleIds userSpaceRoleIds = spaceRepository.createUserSpaceRole(spaceId, new CreateUserSpaceRoleRequest(recipientUserId, SpaceRole.OWNER));

        return spaceMapper.convertToUserSpaceRoleIdsResponse(userSpaceRoleIds);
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

    public List<SpaceRole> getSpaceRolesForUser(String spaceId, UUID userId) {
        if (!(authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasSpacePermission(spaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this space");
            } else {
                throw new SpaceNotFoundException(spaceId);
            }
        }

        return spaceRepository.getRolesForUserSpace(userId, spaceId);
    }
}