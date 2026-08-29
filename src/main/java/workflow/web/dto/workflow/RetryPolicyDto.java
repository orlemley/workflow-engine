package workflow.web.dto.workflow;

public class RetryPolicyDto {
    public String strategy;
    public Integer maxAttempts;
    public Long initialDelayMs;

    public RetryPolicyDto(String strategy, Integer maxAttempts, Long initialDelayMs) {
        this.strategy = strategy;
        this.maxAttempts = maxAttempts;
        this.initialDelayMs = initialDelayMs;
    }
}