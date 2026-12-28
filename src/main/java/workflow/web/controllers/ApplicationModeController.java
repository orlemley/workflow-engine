package workflow.web.controllers;

import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import workflow.web.dto.applicationmode.ApplicationModeResponse;
import workflow.web.exceptions.UnknownApplicationModeException;

@RestController
@RequestMapping("/api/application-mode")
public class ApplicationModeController {
    private final Environment environment;

    public ApplicationModeController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping
    public ApplicationModeResponse getApplicationMode() {
        boolean desktop = environment.matchesProfiles("desktop");
        boolean server = environment.matchesProfiles("server");

        if (desktop == server) {
            throw new UnknownApplicationModeException(environment.getProperty("spring.profiles.active"));
        }

        return new ApplicationModeResponse(desktop ? "desktop" : "server");
    }
}