package workflow.engine.support.implementations.failthensucceed;

public class ExampleFailThenSucceedTaskInput {
    private final String exampleInput;
    private final Integer failuresBeforeSuccess;

    public ExampleFailThenSucceedTaskInput(String exampleInput, Integer failuresBeforeSuccess) {
        if (failuresBeforeSuccess == null || failuresBeforeSuccess < 0) {
            throw new IllegalArgumentException("Max attempt count cannot be null or less than 0");
        }

        this.exampleInput = exampleInput;
        this.failuresBeforeSuccess = failuresBeforeSuccess;
    }

    public String getExampleInput() {
        return exampleInput;
    }

    public Integer getFailuresBeforeSuccess() {
        return failuresBeforeSuccess;
    }
}