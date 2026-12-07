package workflow.web.persistence.user;

public interface UserRepository {
    User getUserByIdentity(
            String issuer,
            String subject
    );

    void createUserIfDoesNotExist(
            String issuer,
            String subject
    );
}