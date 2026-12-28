package workflow.web.security.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import workflow.web.security.OidcLoginSuccessResponder;

@Configuration
@Profile("desktop")
public class DesktopSecurityConfiguration {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity, @Value("${workflow.desktop.token}") String desktopToken) throws Exception {
        if (desktopToken.isBlank()) {
            throw new IllegalStateException("Missing desktop token");
        }

        httpSecurity.authorizeHttpRequests(requests -> requests
                    .requestMatchers(request -> !(desktopToken.equals(request.getHeader("X-Workflow-Desktop-Token"))))
                    .denyAll()
                    .requestMatchers("/", "/index.html", "/workflows/new", "/oauth/**", "/login/**", "/error", "/assets/**", "/actuator/health/readiness", "/api/**", "/workflows/**", "/compiled-workflows/**", "/workflow-runs/**")
                    .permitAll()
                    .anyRequest()
                    .denyAll()
        )
        .csrf(csrf -> csrf.disable());

        return httpSecurity.build();
    }
}