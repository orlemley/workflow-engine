package workflow.web.persistence.user;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    User getUserByIdentity(
            String issuer,
            String subject
    );

    Optional<User> findUserByIdentity(
            String issuer,
            String subject
    );

    Optional<User> findUserByUserId(
            UUID userId
    );

    Optional<User> findUserByUserIdForUpdate(
            UUID userId
    );

    List<User> searchUsersByNameAndTag(
            String query
    );

    boolean createUserIfDoesNotExist(
            String issuer,
            String subject,
            String userName,
            String userTag,
            String defaultSpaceId
    );
}