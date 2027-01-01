package workflow.engine.task.tasks.httprequest;

import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.*;

public class HttpTaskPolicyEnforcer {
    // Conservative public-address policy: exclude IANA special-purpose ranges and multicast.
    // https://www.iana.org/assignments/iana-ipv4-special-registry/ (2026-12-08)
    // https://www.iana.org/assignments/iana-ipv6-special-registry/ (2025-10-09)
    // IPv6 public access is additionally limited to global unicast space (2000::/3).
    private static final List<NetworkRange> nonPublicNetworkRanges = Set.of(
            "0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8",
            "169.254.0.0/16", "172.16.0.0/12", "192.0.0.0/24", "192.0.2.0/24",
            "192.31.196.0/24", "192.52.193.0/24", "192.88.99.0/24", "192.168.0.0/16",
            "192.175.48.0/24", "198.18.0.0/15", "198.51.100.0/24", "203.0.113.0/24",
            "224.0.0.0/4", "240.0.0.0/4",
            "2001::/23", "2001:db8::/32", "2002::/16", "2620:4f:8000::/48", "3fff::/20"
    ).stream()
            .map(NetworkRange::new)
            .toList();

    private final HttpAccessMode mode;
    private final Map<String, Set<String>> allowedOriginsByHost = new HashMap<>();
    private final Map<String, List<NetworkRange>> allowedNetworkRangesByHost = new HashMap<>();
    private final List<NetworkRange> blockedNetworkRanges;

    public HttpTaskPolicyEnforcer(HttpTaskPolicy httpTaskPolicy) {
        if (httpTaskPolicy == null) {
            throw new IllegalArgumentException("Http task policy cannot be null");
        }

        mode = httpTaskPolicy.getMode();

        blockedNetworkRanges = new ArrayList<>();

        for (String networkRange : httpTaskPolicy.getBlockedNetworkRanges()) {
            blockedNetworkRanges.add(new NetworkRange(networkRange));
        }

        if (mode == HttpAccessMode.UNRESTRICTED && !(httpTaskPolicy.getHttpAllowedDestinations().isEmpty())) {
            throw new IllegalArgumentException("Unrestricted HTTP access cannot have allowed destinations");
        }

        Map<String, Set<String>> configuredNetworkRangesByHost = new HashMap<>();

        for (HttpAllowedDestination destination : httpTaskPolicy.getHttpAllowedDestinations()) {
            String host = normalizeHost(destination.getHost());
            String scheme = normalizeScheme(destination.getScheme());

            Set<String> destinationAllowedNetworkRangeStrings = destination.getAllowedNetworkRanges();
            Set<String> existingNetworkRanges = configuredNetworkRangesByHost.putIfAbsent(host, destinationAllowedNetworkRangeStrings);

            if (existingNetworkRanges != null && !(existingNetworkRanges.equals(destinationAllowedNetworkRangeStrings))) {
                throw new IllegalArgumentException("Allowed network ranges must be the same for all destinations under hostname '" + host + "'");
            }

            allowedOriginsByHost.computeIfAbsent(host, key -> new HashSet<>()).add(scheme + ":" + destination.getPort());

            List<NetworkRange> hostAllowedNetworkRanges = new ArrayList<>();

            for (String networkRange : destinationAllowedNetworkRangeStrings) {
                hostAllowedNetworkRanges.add(new NetworkRange(networkRange));
            }

            allowedNetworkRangesByHost.put(host, hostAllowedNetworkRanges);
        }
    }

    public void authorizeRequest(URI uri) {
        if (uri == null || uri.isOpaque() || uri.getHost() == null || uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("HTTP request must have a valid URL without embedded credentials");
        }

        String scheme = normalizeScheme(uri.getScheme());
        String host = normalizeHost(uri.getHost());
        int port = uri.getPort() == -1 ? (scheme.equals("https") ? 443 : 80) : uri.getPort();

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("HTTP port must be an integer from 1 through 65535");
        }

        if (mode == HttpAccessMode.DISABLED) {
            throw new HttpTaskPolicyException("HTTP request cannot be authorized because HTTP tasks are disabled");
        }

        Set<String> allowedOrigins = allowedOriginsByHost.get(host);

        if (allowedOrigins != null) {
            if (!(allowedOrigins.contains(scheme + ":" + port))) {
                throw new HttpTaskPolicyException("HTTP origin is not allowed for hostname '" + host + "'");
            }
        } else {
            if (mode == HttpAccessMode.ALLOWLIST_ONLY) {
                throw new HttpTaskPolicyException("HTTP hostname is not allowed: " + host);
            }
        }

        if (isAddressLiteral(host)) {
            InetAddress parsedAddress = parseAddress(host);
            InetAddress[] inetAddressArray = new InetAddress[1];
            inetAddressArray[0] = parsedAddress;

            authorizeAddresses(host, inetAddressArray);
        }
    }

    public void authorizeAddresses(String host, InetAddress[] addresses) {
        String normalizedHost = normalizeHost(host);

        if (mode == HttpAccessMode.DISABLED) {
            throw new HttpTaskPolicyException("HTTP addresses cannot be authorized because HTTP tasks are disabled");
        }

        if (addresses == null) {
            throw new IllegalArgumentException("HTTP destination addresses cannot be null");
        }

        if (addresses.length == 0) {
            throw new IllegalArgumentException("HTTP destination addresses cannot be empty");
        }

        List<NetworkRange> allowedNetworkRanges = allowedNetworkRangesByHost.get(normalizedHost);

        for (InetAddress address : addresses) {
            if (address == null) {
                // Actual Illegal Argument
                throw new IllegalArgumentException("HTTP destination address cannot be null");
            }

            InetAddress normalizedAddress = normalizeAddress(address);

            if (matchesNetworkRange(normalizedAddress, blockedNetworkRanges)) {
                throw new HttpTaskPolicyException("HTTP destination address is explicitly blocked: " + normalizedAddress.getHostAddress());
            }

            if (mode == HttpAccessMode.UNRESTRICTED) {
                continue;
            }

            if (allowedNetworkRanges != null) {
                // An empty list means this hostname has no IP range restriction.
                if (!(allowedNetworkRanges.isEmpty()) && !(matchesNetworkRange(normalizedAddress, allowedNetworkRanges))) {
                    throw new HttpTaskPolicyException("HTTP destination is outside the allowed ranges for hostname '" + normalizedHost + "'");
                }
            } else if (mode == HttpAccessMode.ALLOWLIST_ONLY) {
                throw new HttpTaskPolicyException("HTTP hostname is not allowed: " + normalizedHost);
            } else {
                 if (!(isPublicAddress(normalizedAddress))) {
                    throw new HttpTaskPolicyException("HTTP destination is not public: " + normalizedAddress.getHostAddress());
                }
            }
        }
    }

    public static InetAddress parseAddress(String address) {
        if (address.contains("%") || !(isAddressLiteral(address))) {
            throw new IllegalArgumentException("Network address must be an IPv4 or IPv6 literal: " + address);
        }

        try {
            return InetAddress.getByName(address);
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException("Invalid network address: " + address, exception);
        }
    }

    private static boolean isPublicAddress(InetAddress address) {
        byte[] bytes = address.getAddress();

        if (bytes.length == 16 && (bytes[0] & 0xe0) != 0x20) {
            return false;
        }

        return !(matchesNetworkRange(address, nonPublicNetworkRanges));
    }

    private static String normalizeScheme(String scheme) {
        if (scheme == null) {
            throw new IllegalArgumentException("HTTP request scheme cannot be null");
        }

        String lowerCaseScheme = scheme.toLowerCase(Locale.ROOT);

        if (!(lowerCaseScheme.equals("http") || lowerCaseScheme.equals("https"))) {
            throw new IllegalArgumentException("HTTP request scheme must be http or https");
        }

        return lowerCaseScheme;
    }

    private static String normalizeHost(String host) {
        if (host == null || host.isBlank() || host.contains("%")) {
            throw new IllegalArgumentException("HTTP hostname cannot be null or blank or contain a scope identifier");
        }

        String normalizedHost = host;

        if (normalizedHost.startsWith("[") && normalizedHost.endsWith("]")) {
            normalizedHost = normalizedHost.substring(1, normalizedHost.length() - 1);
        }

        if (normalizedHost.contains(":")) {
            return parseAddress(normalizedHost).getHostAddress();
        }

        if (normalizedHost.endsWith(".")) {
            normalizedHost = normalizedHost.substring(0, normalizedHost.length() - 1);
        }

        normalizedHost = IDN.toASCII(normalizedHost, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);

        if (normalizedHost.isBlank()) {
            throw new IllegalArgumentException("HTTP hostname cannot be blank");
        }

        return normalizedHost;
    }

    private static boolean isAddressLiteral(String address) {
        return address.contains(":") || address.matches("([0-9]{1,3}\\.){3}[0-9]{1,3}");
    }

    private static InetAddress normalizeAddress(InetAddress address) {
        byte[] bytes = address.getAddress();

        if (bytes.length == 16) {
            boolean mappedAddress = bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff;

            for (int i = 0; i < 10; i++) {
                mappedAddress = mappedAddress && bytes[i] == 0;
            }

            if (mappedAddress) {
                try {
                    return InetAddress.getByAddress(Arrays.copyOfRange(bytes, 12, 16));
                } catch (UnknownHostException exception) {
                    throw new IllegalStateException("Invalid IPv4-mapped address", exception);
                }
            }
        }

        return address;
    }

    private static List<NetworkRange> parseNetworkRanges(Set<String> networkRanges) {
        List<NetworkRange> parsedNetworkRanges = new ArrayList<>();

        for (String networkRange : networkRanges) {
            parsedNetworkRanges.add(new NetworkRange(networkRange));
        }

        return parsedNetworkRanges;
    }

    private static boolean matchesNetworkRange(InetAddress address, List<NetworkRange> networkRanges) {
        for (NetworkRange networkRange : networkRanges) {
            if (networkRange.matches(address)) {
                return true;
            }
        }

        return false;
    }
}
