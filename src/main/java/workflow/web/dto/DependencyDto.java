package workflow.web.dto;

public class DependencyDto {
    public String from;
    public String to;

    public DependencyDto(String from, String to) {
        this.from = from;
        this.to = to;
    }
}