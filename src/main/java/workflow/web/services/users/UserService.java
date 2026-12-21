package workflow.web.services.users;

import org.springframework.transaction.annotation.Transactional;
import workflow.web.dto.space.CreateSpaceRequest;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.persistence.authorization.SpaceRole;
import workflow.web.persistence.space.Space;
import workflow.web.persistence.space.SpaceRepository;
import workflow.web.persistence.user.User;
import workflow.web.persistence.user.UserRepository;
import workflow.web.security.CurrentUserProvider;

import java.util.Optional;
import java.util.UUID;

public class UserService {
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final SpaceRepository spaceRepository;

    public UserService(UserRepository userRepository, CurrentUserProvider currentUserProvider, SpaceRepository spaceRepository) {
        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
        }

        if (currentUserProvider == null) {
            throw new IllegalArgumentException("Current user provider cannot be null");
        }

        if (spaceRepository == null) {
            throw new IllegalArgumentException("Space repository cannot be null");
        }

        this.userRepository = userRepository;
        this.currentUserProvider = currentUserProvider;
        this.spaceRepository = spaceRepository;
    }

    @Transactional
    public User createUserIfDoesNotExist(String issuer, String subject, String userName) {
        Optional<User> optionalUser = userRepository.findUserByIdentity(issuer, subject);

        if (optionalUser.isPresent()) {
            return optionalUser.get();
        }

        Space space = spaceRepository.createSpace(new CreateSpaceRequest("Default"));

        String spaceId = space.getSpaceId();

        userRepository.createUserIfDoesNotExist(issuer, subject, userName, spaceId);

        User user = currentUserProvider.getCurrentUser();
        UUID userId = user.getUserId();

        spaceRepository.createUserSpaceRole(new CreateUserSpaceRoleRequest(userId, spaceId, SpaceRole.OWNER));

        return user;
    }
}