package workflow.web.security.currentuser;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import workflow.web.persistence.user.User;
import workflow.web.persistence.user.UserRepository;

@Component
@Profile("desktop")
public class DesktopCurrentUserProvider implements CurrentUserProvider {
    private final UserRepository userRepository;

    public DesktopCurrentUserProvider(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public User getCurrentUser() {
        return userRepository.getUserByIdentity("desktop", "desktop-user");
    }
}