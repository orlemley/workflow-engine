package workflow.web.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import workflow.web.persistence.user.User;
import workflow.web.persistence.user.UserRepository;

@Component
public class CurrentUserProvider {
    private final UserRepository userRepository;

    public CurrentUserProvider(UserRepository userRepository) {
        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
        }

        this.userRepository = userRepository;
    }

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !(authentication.getPrincipal() instanceof OidcUser)) {
            throw new IllegalStateException("No current OIDC user exists");
        }

        OidcUser principal = (OidcUser) (authentication.getPrincipal());
        String issuer = principal.getIssuer().toString();
        String subject = principal.getSubject();

        return userRepository.getUserByIdentity(issuer, subject);
    }
}