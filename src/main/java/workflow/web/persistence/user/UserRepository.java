package workflow.web.persistence.user;

import java.util.Optional;

public interface UserRepository {
    User getUserByIdentity(
            String issuer,
            String subject
    );

    Optional<User> findUserByIdentity(
            String issuer,
            String subject
    );

    void createUserIfDoesNotExist(
            String issuer,
            String subject,
            String userName,
            String defaultSpaceId
    );
}