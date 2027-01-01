package workflow.web.dto.http;

import java.util.List;
import java.util.Set;

public class AllowedDestination {
    private final String host;
    private final Set<String> allowedNetworkRanges;
    private final List<Origin> origins;

    public AllowedDestination(String host, Set<String> allowedNetworkRanges, List<Origin> origins) {
        this.host = host;
        this.allowedNetworkRanges = allowedNetworkRanges == null ? Set.of() : allowedNetworkRanges;
        this.origins = origins == null ? List.of() : origins;
    }

    public String getHost() {
        return host;
    }

    public Set<String> getAllowedNetworkRanges() {
        return allowedNetworkRanges;
    }

    public List<Origin> getOrigins() {
        return origins;
    }
}