package workflow.web.dto.http;

public class Origin {
    private final String scheme;
    private final int port;

    public Origin(String scheme, int port) {
        this.scheme = scheme;
        this.port = port;
    }

    public String getScheme() {
        return scheme;
    }

    public int getPort() {
        return port;
    }
}