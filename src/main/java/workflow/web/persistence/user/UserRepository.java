package workflow.web.persistence.user;

public interface UserRepository {
    public User getUserByIdentity(
            String issuer,
            String subject
    );

    public void createUserIfDoesNotExist(
            String issuer,
            String subject
    );
}