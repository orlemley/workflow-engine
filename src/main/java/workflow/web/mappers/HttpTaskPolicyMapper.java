package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.engine.task.tasks.httprequest.HttpAllowedDestination;
import workflow.engine.task.tasks.httprequest.HttpTaskPolicy;
import workflow.web.config.HttpTaskPolicyConfigurationProperties;
import workflow.web.dto.http.AllowedDestination;
import workflow.web.dto.http.Origin;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class HttpTaskPolicyMapper {
    public HttpTaskPolicy convertToHttpTaskPolicy(HttpTaskPolicyConfigurationProperties httpTaskPolicyConfiguration) {
        Set<AllowedDestination> allowedDestinations = httpTaskPolicyConfiguration.getAllowedDestinations();

        Set<HttpAllowedDestination> httpAllowedDestinations = new HashSet<>();

        for (AllowedDestination allowedDestination : allowedDestinations) {
            List<Origin> origins = allowedDestination.getOrigins();

            if (origins.isEmpty()) {
                throw new IllegalArgumentException("Allowed destination must have at least one origin to be mapped to an http allowed destination");
            }

            for (Origin origin : origins) {
                HttpAllowedDestination httpAllowedDestination = new HttpAllowedDestination(
                        origin.getScheme(),
                        allowedDestination.getHost(),
                        origin.getPort(),
                        allowedDestination.getAllowedNetworkRanges()
                );

                httpAllowedDestinations.add(httpAllowedDestination);
            }
        }

        return new HttpTaskPolicy(
                httpTaskPolicyConfiguration.getMode(),
                httpAllowedDestinations,
                httpTaskPolicyConfiguration.getBlockedNetworkRanges()
        );
    }
}