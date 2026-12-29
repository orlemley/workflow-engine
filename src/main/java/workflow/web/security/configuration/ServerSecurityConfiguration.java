package workflow.web.security.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import workflow.web.security.OidcLoginSuccessResponder;

@Configuration
@Profile("server")
public class ServerSecurityConfiguration {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity, OidcLoginSuccessResponder oidcLoginSuccessResponder) throws Exception {
        HttpSessionRequestCache requestCache = new HttpSessionRequestCache();

        requestCache.setRequestMatcher(request ->
                "GET".equals(request.getMethod())
                        && !(PathPatternRequestMatcher.withDefaults())
                        .matcher("/api/**")
                        .matches(request)
        );

        httpSecurity.authorizeHttpRequests(requests -> requests
                .requestMatchers("/", "/index.html", "/workflows/new", "/oauth/**", "/login/**", "/error", "/assets/**", "/api/application-mode")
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
        )
        .requestCache(cache -> cache.requestCache(requestCache));

        return httpSecurity.build();
    }

    @Bean
    SecurityContextLogoutHandler securityContextLogoutHandler() {
        return new SecurityContextLogoutHandler();
    }
}