package workflow.web.persistence.user;

public interface UserRepository {
    public User getUserByIdentity(
            String issuer,
            String subject
    );
}