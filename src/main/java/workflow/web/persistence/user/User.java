package workflow.web.persistence.user;

import java.util.UUID;

public class User {
    private final UUID userId;
    private final String issuer;
    private final String subject;
    private final String userName;
    private final String userTag;
    private final String defaultSpaceId;

    public User(UUID userId, String issuer, String subject, String userName, String userTag, String defaultSpaceId) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("User name cannot be null or blank");
        }

        if (userTag == null || userTag.isBlank()) {
            throw new IllegalArgumentException("User tag cannot be null or blank");
        }

        if (defaultSpaceId == null || defaultSpaceId.isBlank()) {
            throw new IllegalArgumentException("Default space id cannot be null or blank");
        }

        this.userId = userId;
        this.issuer = issuer;
        this.subject = subject;
        this.userName = userName;
        this.userTag = userTag;
        this.defaultSpaceId = defaultSpaceId;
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

    public String getUserName() {
        return userName;
    }

    public String getUserTag() {
        return userTag;
    }

    public String getDefaultSpaceId() {
        return defaultSpaceId;
    }
}