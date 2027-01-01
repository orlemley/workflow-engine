package workflow.engine.task.tasks.httprequest;

import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;

import java.net.InetAddress;
import java.net.UnknownHostException;

public class HttpTaskDnsResolver implements DnsResolver {
    private final DnsResolver dnsResolver;
    private final HttpTaskPolicyEnforcer httpTaskPolicyEnforcer;

    public HttpTaskDnsResolver(HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        this(SystemDefaultDnsResolver.INSTANCE, httpTaskPolicyEnforcer);
    }

    public HttpTaskDnsResolver(DnsResolver dnsResolver, HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        if (dnsResolver == null) {
            throw new IllegalArgumentException("DNS resolver cannot be null");
        }

        if (httpTaskPolicyEnforcer == null) {
            throw new IllegalArgumentException("Http task policy enforcer cannot be null");
        }

        this.dnsResolver = dnsResolver;
        this.httpTaskPolicyEnforcer = httpTaskPolicyEnforcer;
    }

    @Override
    public InetAddress[] resolve(String host) throws UnknownHostException {
        InetAddress[] addresses = dnsResolver.resolve(host);

        if (addresses.length == 0) {
            throw new UnknownHostException("HTTP hostname has no resolved addresses: " + host);
        }

        httpTaskPolicyEnforcer.authorizeAddresses(host, addresses);

        return addresses;
    }

    @Override
    public String resolveCanonicalHostname(String host) throws UnknownHostException {
        return dnsResolver.resolveCanonicalHostname(host);
    }

}
