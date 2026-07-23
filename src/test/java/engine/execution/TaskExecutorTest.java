package engine.execution;

import java.util.Map;

import engine.support.implementations.basic.ExampleTaskInputMapper;
import engine.support.implementations.failthensucceed.ExampleFailThenSucceedTaskException;
import engine.support.implementations.failthensucceed.ExampleFailThenSucceedTaskInput;
import engine.support.implementations.failthensucceed.ExampleFailThenSucceedTaskInputMapper;
import engine.support.implementations.failthensucceed.ExampleFailThenSucceedTaskOutput;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import engine.policy.RetryPolicy;
import engine.task.TaskType;
import engine.task.TaskTypeRegistration;
import engine.support.TestHelpers;
import engine.support.implementations.basic.ExampleTaskInput;
import engine.support.implementations.basic.ExampleTaskOutput;

class TaskExecutorTest {
    private final TaskExecutor executor = new TaskExecutor(new OutputValidator());

    @Test
    void returnsSuccessOnFirstAttempt() {
        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(new TaskType("basic", 1));

        ExampleTaskInputMapper inputMapper = new ExampleTaskInputMapper();
        ExampleTaskInput mappedInput = inputMapper.map(Map.of("exampleInput", "example text"));

        TaskExecutionResult result = executor.execute("task-1", mappedInput, RetryPolicy.none(), registration);

        assertEquals(TaskStatus.SUCCEEDED, result.getStatus());
        assertEquals(1, result.getAttemptCount());
        assertEquals(Map.of("exampleOutput", "example text executed"), result.getOutput());
    }

    @Test
    void retriesFailureUntilSuccess() {
        TaskTypeRegistration<ExampleFailThenSucceedTaskInput, ExampleFailThenSucceedTaskOutput> registration = TestHelpers.createFailThenSucceedTestRegistration(new TaskType("fail-then-succeed", 1));

        ExampleFailThenSucceedTaskInputMapper inputMapper = new ExampleFailThenSucceedTaskInputMapper();
        ExampleFailThenSucceedTaskInput mappedInput = inputMapper.map(Map.of("exampleInput", "example text", "failuresBeforeSuccess", 2));

        TaskExecutionResult result = executor.execute("task-1", mappedInput, RetryPolicy.fixedDelay(3, 1), registration);

        assertEquals(TaskStatus.SUCCEEDED, result.getStatus());
        assertEquals(3, result.getAttemptCount());
    }

    @Test
    void convertsThrownExecutorExceptionIntoFailedAttempt() {
        TaskTypeRegistration<ExampleFailThenSucceedTaskInput, ExampleFailThenSucceedTaskOutput> registration = TestHelpers.createFailThenSucceedTestRegistration(new TaskType("fail-then-succeed", 1));

        ExampleFailThenSucceedTaskInputMapper inputMapper = new ExampleFailThenSucceedTaskInputMapper();
        ExampleFailThenSucceedTaskInput mappedInput = inputMapper.map(Map.of("exampleInput", "example text", "failuresBeforeSuccess", 1));

        TaskExecutionResult result = executor.execute("task-1", mappedInput, RetryPolicy.none(), registration);

        Throwable error = result.getError();

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertInstanceOf(ExampleFailThenSucceedTaskException.class, error);
        assertEquals("Failed on attempt 1; Would succeed on attempt 2", error.getMessage());
        assertEquals(1, result.getAttemptCount());
    }

    @Test
    void retriesWhenSuccessfulOutputFailsValidation() {
        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createSchemaMismatchTestRegistration(new TaskType("basic", 1));

        ExampleTaskInputMapper inputMapper = new ExampleTaskInputMapper();
        ExampleTaskInput mappedInput = inputMapper.map(Map.of("exampleInput", "example text"));

        TaskExecutionResult result = executor.execute("task-1", mappedInput, RetryPolicy.fixedDelay(3, 1), registration);

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertEquals(3, result.getAttemptCount());
    }
}
