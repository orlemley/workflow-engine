package workflow.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import workflow.engine.task.tasks.httprequest.HttpAccessMode;
import workflow.web.dto.http.AllowedDestination;

import java.util.Set;

@Component
@Profile("server")
@ConfigurationProperties(prefix = "workflow.http", ignoreUnknownFields = false)
public class HttpTaskPolicyConfigurationProperties {
    private HttpAccessMode mode = HttpAccessMode.DISABLED;
    private Set<AllowedDestination> allowedDestinations = Set.of();
    private Set<String> blockedNetworkRanges = Set.of();

    public HttpTaskPolicyConfigurationProperties() {}

    public HttpAccessMode getMode() {
        return mode;
    }

    public Set<AllowedDestination> getAllowedDestinations() {
        return allowedDestinations;
    }

    public Set<String> getBlockedNetworkRanges() {
        return blockedNetworkRanges;
    }

    public void setMode(HttpAccessMode mode) {
        this.mode = mode;
    }

    public void setAllowedDestinations(Set<AllowedDestination> allowedDestinations) {
        this.allowedDestinations = allowedDestinations;
    }

    public void setBlockedNetworkRanges(Set<String> blockedNetworkRanges) {
        this.blockedNetworkRanges = blockedNetworkRanges;
    }
}