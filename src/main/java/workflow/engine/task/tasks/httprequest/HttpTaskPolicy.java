package workflow.engine.task.tasks.httprequest;

import java.util.Set;

public class HttpTaskPolicy {
    private final HttpAccessMode mode;
    private final Set<HttpAllowedDestination> httpAllowedDestinations;
    private final Set<String> blockedNetworkRanges;

    public HttpTaskPolicy(HttpAccessMode mode, Set<HttpAllowedDestination> httpAllowedDestinations) {
        this(mode, httpAllowedDestinations, Set.of());
    }

    public HttpTaskPolicy(HttpAccessMode mode, Set<HttpAllowedDestination> httpAllowedDestinations, Set<String> blockedNetworkRanges) {
        if (mode == null) {
            throw new IllegalArgumentException("Http access mode cannot be null");
        }

        if (httpAllowedDestinations == null) {
            throw new IllegalArgumentException("Http allowed destinations set cannot be null");
        }

        if (blockedNetworkRanges == null) {
            throw new IllegalArgumentException("Http blocked network ranges cannot be null");
        }

        this.mode = mode;
        this.httpAllowedDestinations = Set.copyOf(httpAllowedDestinations);
        this.blockedNetworkRanges = Set.copyOf(blockedNetworkRanges);
    }

    public HttpAccessMode getMode() {
        return mode;
    }

    public Set<HttpAllowedDestination> getHttpAllowedDestinations() {
        return httpAllowedDestinations;
    }

    public Set<String> getBlockedNetworkRanges() {
        return blockedNetworkRanges;
    }

    public static HttpTaskPolicy unrestricted() {
        return new HttpTaskPolicy(HttpAccessMode.UNRESTRICTED, Set.of());
    }

    public static HttpTaskPolicy unrestricted(Set<String> blockedNetworkRanges) {
        return new HttpTaskPolicy(HttpAccessMode.UNRESTRICTED, Set.of(), blockedNetworkRanges);
    }

    public static HttpTaskPolicy publicWebAndAllowList(Set<HttpAllowedDestination> httpAllowedDestinations) {
        return new HttpTaskPolicy(HttpAccessMode.PUBLIC_WEB_AND_ALLOWLIST, httpAllowedDestinations);
    }

    public static HttpTaskPolicy publicWebAndAllowList(Set<HttpAllowedDestination> httpAllowedDestinations, Set<String> blockedNetworkRanges) {
        return new HttpTaskPolicy(HttpAccessMode.PUBLIC_WEB_AND_ALLOWLIST, httpAllowedDestinations, blockedNetworkRanges);
    }

    public static HttpTaskPolicy publicWeb() {
        return new HttpTaskPolicy(HttpAccessMode.PUBLIC_WEB_AND_ALLOWLIST, Set.of());
    }

    public static HttpTaskPolicy publicWeb(Set<String> blockedNetworkRanges) {
        return new HttpTaskPolicy(HttpAccessMode.PUBLIC_WEB_AND_ALLOWLIST, Set.of(), blockedNetworkRanges);
    }

    public static HttpTaskPolicy allowList(Set<HttpAllowedDestination> httpAllowedDestinations) {
        return new HttpTaskPolicy(HttpAccessMode.ALLOWLIST_ONLY, httpAllowedDestinations);
    }

    public static HttpTaskPolicy allowList(Set<HttpAllowedDestination> httpAllowedDestinations, Set<String> blockedNetworkRanges) {
        return new HttpTaskPolicy(HttpAccessMode.ALLOWLIST_ONLY, httpAllowedDestinations, blockedNetworkRanges);
    }

    public static HttpTaskPolicy disabled() {
        return new HttpTaskPolicy(HttpAccessMode.DISABLED, Set.of());
    }
}