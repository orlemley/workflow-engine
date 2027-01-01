package workflow.engine.task.tasks.httprequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.URI;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HttpTaskPolicyEnforcerTest {
    @Test
    void allowsPublicAddresses() {
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb());

        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses("8.8.8.8")));
        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses("2606:4700:4700::1111")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0.0.0.0", "10.0.0.1", "100.64.0.1", "127.0.0.1", "169.254.169.254",
            "172.16.0.1", "192.168.0.1", "192.0.2.1", "198.18.0.1", "198.51.100.1",
            "203.0.113.1", "224.0.0.1", "240.0.0.1", "::", "::1", "fc00::1",
            "fe80::1", "ff02::1", "2001:db8::1", "2002::1", "64:ff9b::808:808",
            "3fff::1", "::ffff:127.0.0.1"
    })
    void rejectsNonPublicAddresses(String address) {
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb());

        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses(address)));
    }

    @Test
    void requiresAllowedHostSchemeAndPort() {
        HttpAllowedDestination destination = new HttpAllowedDestination("https", "INTERNAL.EXAMPLE.", 443, Set.of());
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.allowList(Set.of(destination)));

        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("https://internal.example")));
        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeAddresses("internal.example", resolveAddresses("10.0.0.1")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("https://different.example")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("http://internal.example")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("https://internal.example:8443")));

        HttpTaskPolicyEnforcer publicEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWebAndAllowList(Set.of(destination)));

        assertThrows(HttpTaskPolicyException.class, () -> publicEnforcer.authorizeRequest(URI.create("http://internal.example")));
    }

    @Test
    void requiresAddressesToMatchAllowedRanges() {
        HttpAllowedDestination destination = new HttpAllowedDestination("https", "internal.example", 443, Set.of("10.0.0.0/9", "fd00::/8"));
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.allowList(Set.of(destination)));

        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeAddresses("internal.example", resolveAddresses("10.0.0.0", "10.127.255.255", "fd00::1")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeAddresses("internal.example", resolveAddresses("10.128.0.0")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeAddresses("internal.example", resolveAddresses("fc00::1")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PUBLIC_WEB_AND_ALLOWLIST", "ALLOWLIST_ONLY", "UNRESTRICTED"})
    void blockedRangesOverrideAllowedAddresses(String mode) {
        HttpAccessMode httpAccessMode = HttpAccessMode.valueOf(mode);

        Set<HttpAllowedDestination> destinations = httpAccessMode == HttpAccessMode.UNRESTRICTED
                ? Set.of()
                : Set.of(new HttpAllowedDestination("https", "example.com", 443, Set.of()));

        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(
                new HttpTaskPolicy(
                        httpAccessMode,
                        destinations,
                        Set.of("8.8.8.8", "10.0.0.0/8")
                )
        );

        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses("8.8.8.8")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses("10.0.0.1")));
        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses("1.1.1.1")));
    }

    @Test
    void disablesRequestsOrAllowsUnrestrictedAddresses() {
        HttpTaskPolicyEnforcer disabledEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.disabled());
        HttpTaskPolicyEnforcer unrestrictedEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.unrestricted());

        assertThrows(HttpTaskPolicyException.class, () -> disabledEnforcer.authorizeRequest(URI.create("https://example.com")));
        assertThrows(HttpTaskPolicyException.class, () -> disabledEnforcer.authorizeAddresses("example.com", resolveAddresses("8.8.8.8")));
        assertDoesNotThrow(() -> unrestrictedEnforcer.authorizeRequest(URI.create("http://127.0.0.1")));
        assertDoesNotThrow(() -> unrestrictedEnforcer.authorizeAddresses("internal.example", resolveAddresses("10.0.0.1", "::1")));
    }

    @Test
    void checksLiteralAddressesWithoutResolvingHostnames() {
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb());

        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("https://8.8.8.8")));
        assertDoesNotThrow(() -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("https://[2606:4700:4700::1111]")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("http://127.0.0.1")));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeRequest(URI.create("http://[::ffff:127.0.0.1]")));
    }

    @Test
    void rejectsEntireAnswerWhenOneAddressIsNotAllowed() {
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb());

        assertThrows(HttpTaskPolicyException.class, () -> httpTaskPolicyEnforcer.authorizeAddresses("example.com", resolveAddresses("8.8.8.8", "10.0.0.1")));
    }

    @Test
    void rejectsInvalidPolicyConfiguration() {
        HttpAllowedDestination firstDestination = new HttpAllowedDestination("https", "INTERNAL.EXAMPLE.", 443, Set.of("10.0.0.0/8"));
        HttpAllowedDestination secondDestination = new HttpAllowedDestination("http", "internal.example", 80, Set.of());

        assertThrows(IllegalArgumentException.class, () -> new HttpTaskPolicyEnforcer(HttpTaskPolicy.allowList(Set.of(firstDestination, secondDestination))));
        assertThrows(IllegalArgumentException.class, () -> new HttpTaskPolicyEnforcer(new HttpTaskPolicy(HttpAccessMode.PUBLIC_WEB_AND_ALLOWLIST, Set.of(), Set.of("10.0.0.0/33"))));
        assertThrows(IllegalArgumentException.class, () -> new HttpTaskPolicyEnforcer(new HttpTaskPolicy(HttpAccessMode.UNRESTRICTED, Set.of(firstDestination))));
    }

    private InetAddress[] resolveAddresses(String... addresses) throws Exception {
        InetAddress[] resolvedAddresses = new InetAddress[addresses.length];

        for (int i = 0; i < addresses.length; i++) {
            resolvedAddresses[i] = InetAddress.getByName(addresses[i]);
        }

        return resolvedAddresses;
    }
}
