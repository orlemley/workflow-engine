package workflow.web.security.currentuser;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import workflow.web.persistence.user.User;
import workflow.web.persistence.user.UserRepository;

@Component
@Profile("server")
public class ServerCurrentUserProvider implements CurrentUserProvider {
    private final UserRepository userRepository;

    public ServerCurrentUserProvider(UserRepository userRepository) {
        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
        }

        this.userRepository = userRepository;
    }

    @Override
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