package workflow.engine.task.tasks.httprequest;

import java.util.Set;

public class HttpAllowedDestination {
    private final String scheme;
    private final String host;
    private final int port;
    private final Set<String> allowedNetworkRanges;

    public HttpAllowedDestination(String scheme, String host, int port, Set<String> allowedNetworkRanges) {
        if (scheme == null || scheme.isBlank()) {
            throw new IllegalArgumentException("Http scheme cannot be null or blank");
        }

        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Http host cannot be null or blank");
        }

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Http port must be an integer from 1 through 65535");
        }

        this.scheme = scheme;
        this.host = host;
        this.port = port;

        // An empty list means this hostname has no IP range restriction.
        this.allowedNetworkRanges = allowedNetworkRanges == null ? Set.of() : Set.copyOf(allowedNetworkRanges);
    }

    public String getScheme() {
        return scheme;
    }

    public String getHost() {
        return host;
    }

    public Set<String> getAllowedNetworkRanges() {
        return allowedNetworkRanges;
    }

    public int getPort() {
        return port;
    }
}