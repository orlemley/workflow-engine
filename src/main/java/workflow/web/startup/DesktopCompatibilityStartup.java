package workflow.web.startup;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import workflow.web.services.users.DesktopCompatibilityService;

@Component
@Profile("desktop")
public class DesktopCompatibilityStartup implements ApplicationRunner {
    private final DesktopCompatibilityService desktopCompatibilityService;

    public DesktopCompatibilityStartup(DesktopCompatibilityService desktopCompatibilityService) {
        this.desktopCompatibilityService = desktopCompatibilityService;
    }

    @Override
    public void run(ApplicationArguments applicationArguments) {
        desktopCompatibilityService.ensureUserAndDefaultSpaceExist();
    }
}