package workflow.engine.task.tasks.httprequest;

import java.net.InetAddress;

import static workflow.engine.task.tasks.httprequest.HttpTaskPolicyEnforcer.parseAddress;

public class NetworkRange {
    private final byte[] address;
    private final int prefixLength;

    public NetworkRange(String networkRange) {
        String[] rangeParts = networkRange.split("/", -1);

        if (rangeParts.length > 2) {
            throw new IllegalArgumentException("Invalid network range: " + networkRange);
        }

        address = parseAddress(rangeParts[0]).getAddress();
        prefixLength = rangeParts.length == 1 ? (address.length * 8) : Integer.parseInt(rangeParts[1]);

        if (prefixLength < 0 || prefixLength > (address.length * 8)) {
            throw new IllegalArgumentException("Invalid network prefix length: " + networkRange);
        }
    }

    public boolean matches(InetAddress candidate) {
        byte[] candidateAddress = candidate.getAddress();

        if (address.length != candidateAddress.length) {
            return false;
        }

        for (int i = 0; i < prefixLength; i++) {
            int mask = 1 << (7 - i % 8);

            if ((address[i / 8] & mask) != (candidateAddress[i / 8] & mask)) {
                return false;
            }
        }

        return true;
    }
}