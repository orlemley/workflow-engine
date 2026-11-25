package workflow.web.persistence.user;

import java.util.UUID;

public class User {
    private final UUID userId;
    private final String issuer;
    private final String subject;

    public User(UUID userId, String issuer, String subject) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        this.userId = userId;
        this.issuer = issuer;
        this.subject = subject;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getIssuer() {
        return issuer;
    }

    public String getSubject() {
        return subject;
    }
}