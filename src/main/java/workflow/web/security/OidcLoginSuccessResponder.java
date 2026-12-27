package workflow.web.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;
import workflow.web.services.users.UserService;

import java.io.IOException;

@Component
@Profile("server")
public class OidcLoginSuccessResponder extends SavedRequestAwareAuthenticationSuccessHandler {
    private static final Logger log = LoggerFactory.getLogger(OidcLoginSuccessResponder.class);
    private final UserService userService;
    private final SecurityContextLogoutHandler securityContextLogoutHandler;

    public OidcLoginSuccessResponder(UserService userService, SecurityContextLogoutHandler securityContextLogoutHandler) {
        if (userService == null) {
            throw new IllegalArgumentException("User service cannot be null");
        }

        if (securityContextLogoutHandler == null) {
            throw new IllegalArgumentException("Security context logout handler cannot be null");
        }

        this.userService = userService;
        this.securityContextLogoutHandler = securityContextLogoutHandler;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws ServletException, IOException {
        try {
            Object principalObject = authentication.getPrincipal();

            if (principalObject instanceof OidcUser) {
                OidcUser principal = (OidcUser) principalObject;

                String userName = principal.getFullName();

                if (userName == null || userName.isBlank()) {
                    userName = principal.getPreferredUsername();
                }

                if (userName == null || userName.isBlank()) {
                    userName = "User";
                }

                userService.createUserIfDoesNotExist(principal.getIssuer().toString(), principal.getSubject(), userName);
            } else {
                throw new IllegalStateException("Authentication principal was not an OIDC principal");
            }
        } catch (Exception exception) {
            log.error("Failed to provision authenticated user", exception);
            securityContextLogoutHandler.logout(request, response, authentication);
            response.sendRedirect("/login?error");

            return;
        }

        super.onAuthenticationSuccess(request, response, authentication);
    }
}