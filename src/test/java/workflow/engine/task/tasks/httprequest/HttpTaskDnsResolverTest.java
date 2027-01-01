package workflow.engine.task.tasks.httprequest;

import org.apache.hc.client5.http.DnsResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HttpTaskDnsResolverTest {
    private DnsResolver dnsResolver;

    @BeforeEach
    void setUp() {
        dnsResolver = mock(DnsResolver.class);
    }

    @Test
    void returnsAllowedAddressesAndRejectsDeniedAddresses() throws Exception {
        InetAddress[] allowedAddresses = {InetAddress.getByName("8.8.8.8")};
        InetAddress[] deniedAddresses = {InetAddress.getByName("127.0.0.1")};

        HttpTaskDnsResolver httpTaskDnsResolver = new HttpTaskDnsResolver(dnsResolver, new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb()));

        when(dnsResolver.resolve("example.com")).thenReturn(allowedAddresses, deniedAddresses);

        assertSame(allowedAddresses, httpTaskDnsResolver.resolve("example.com"));
        assertThrows(HttpTaskPolicyException.class, () -> httpTaskDnsResolver.resolve("example.com"));
    }

    @Test
    void reportsEmptyAnswersAndPreservesLookupFailures() throws Exception {
        UnknownHostException exception = new UnknownHostException("Lookup failed");

        HttpTaskDnsResolver httpTaskDnsResolver = new HttpTaskDnsResolver(dnsResolver, new HttpTaskPolicyEnforcer(HttpTaskPolicy.publicWeb()));

        when(dnsResolver.resolve("example.com")).thenReturn(new InetAddress[0]).thenThrow(exception);

        assertThrows(UnknownHostException.class, () -> httpTaskDnsResolver.resolve("example.com"));
        assertSame(exception, assertThrows(UnknownHostException.class, () -> httpTaskDnsResolver.resolve("example.com")));
    }
}