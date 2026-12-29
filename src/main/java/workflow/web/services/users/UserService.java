package workflow.web.services.users;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import workflow.web.dto.space.CreateSpaceRequest;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.dto.user.UserResponse;
import workflow.web.mappers.UserMapper;
import workflow.web.persistence.authorization.SpaceRole;
import workflow.web.persistence.space.Space;
import workflow.web.persistence.space.SpaceRepository;
import workflow.web.persistence.user.User;
import workflow.web.persistence.user.UserNotFoundException;
import workflow.web.persistence.user.UserRepository;
import workflow.web.security.currentuser.CurrentUserProvider;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final SpaceRepository spaceRepository;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, CurrentUserProvider currentUserProvider, SpaceRepository spaceRepository, UserMapper userMapper) {
        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
        }

        if (currentUserProvider == null) {
            throw new IllegalArgumentException("Current user provider cannot be null");
        }

        if (spaceRepository == null) {
            throw new IllegalArgumentException("Space repository cannot be null");
        }

        if (userMapper == null) {
            throw new IllegalArgumentException("User mapper cannot be null");
        }

        this.userRepository = userRepository;
        this.currentUserProvider = currentUserProvider;
        this.spaceRepository = spaceRepository;
        this.userMapper = userMapper;
    }

    @Transactional
    public UserResponse createUserIfDoesNotExist(String issuer, String subject, String userName) {
        Optional<User> optionalUser = userRepository.findUserByIdentity(issuer, subject);

        if (optionalUser.isPresent()) {
            return userMapper.convertToUserResponse(optionalUser.get());
        }

        Space space = spaceRepository.createSpace(new CreateSpaceRequest("Default"));

        String spaceId = space.getSpaceId();

        String baseUserTag = userName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");

        if (baseUserTag.isBlank()) {
            baseUserTag = UUID.randomUUID().toString();
        }

        int suffix = 2;
        String userTag = baseUserTag;

        while (true) {
            boolean created = userRepository.createUserIfDoesNotExist(issuer, subject, userName, userTag, spaceId);

            if (!(created)) {
                Optional<User> optionalCompetingUser = userRepository.findUserByIdentity(issuer, subject);

                if (optionalCompetingUser.isPresent()) {
                    // Delete the space if another server or thread got to create the user first
                    spaceRepository.deleteSpace(spaceId);

                    User competingUser = optionalCompetingUser.get();
                    return userMapper.convertToUserResponse(competingUser);
                } else {
                    userTag = baseUserTag + suffix;
                    suffix++;
                }
            } else {
                break;
            }
        }

        User user = userRepository.getUserByIdentity(issuer, subject);

        UUID userId = user.getUserId();

        spaceRepository.createUserSpaceRole(spaceId, new CreateUserSpaceRoleRequest(userId, SpaceRole.OWNER));

        return userMapper.convertToUserResponse(user);
    }

    public UserResponse getCurrentUser() {
        return userMapper.convertToUserResponse(currentUserProvider.getCurrentUser());
    }

    public UserResponse getUser(UUID userId) {
        User user = userRepository.findUserByUserId(userId).orElseThrow(() -> new UserNotFoundException("Could not find user "));

        return userMapper.convertToUserResponse(user);
    }

    public List<UserResponse> searchUsersByNameAndTag(String query) {
        // Is not case sensitive
        List<User> users = userRepository.searchUsersByNameAndTag(query);

        return users.stream()
                .map(userMapper::convertToUserResponse)
                .toList();
    }
}