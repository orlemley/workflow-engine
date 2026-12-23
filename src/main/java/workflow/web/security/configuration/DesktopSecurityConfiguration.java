package workflow.web.security.configuration;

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
    SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity, OidcLoginSuccessResponder oidcLoginSuccessResponder) throws Exception {
        httpSecurity.authorizeHttpRequests(requests -> requests
                        .requestMatchers("/", "/workflows/new", "/oauth/**", "/login/**", "/error", "/assets/**", "/actuator/health/readiness")
                        .permitAll()
                        .requestMatchers("/api/**", "/workflows/**", "/compiled-workflows/**", "/workflow-runs/**")
                        .authenticated()
                        .anyRequest()
                        .denyAll()
                )
                .oauth2Login(oauth -> oauth.successHandler(oidcLoginSuccessResponder))
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                PathPatternRequestMatcher.withDefaults().matcher("/api/**")
                        )
                );

        return httpSecurity.build();
    }

    @Bean
    SecurityContextLogoutHandler securityContextLogoutHandler() {
        return new SecurityContextLogoutHandler();
    }
}