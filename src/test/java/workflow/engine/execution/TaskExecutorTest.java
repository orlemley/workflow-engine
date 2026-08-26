package workflow.engine.execution;

import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.support.TestHelpers;
import workflow.engine.support.implementations.basic.ExampleTaskInput;
import workflow.engine.support.implementations.basic.ExampleTaskOutput;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TaskExecutorTest {
    private ValueValidator valueValidator;
    private TaskExecutor taskExecutor;
    private TaskAttemptExecutor<String, String> attemptExecutor;
    private TaskOutputMapper<String> outputMapper;
    private TaskFailureClassifier<String> failureClassifier;
    private TaskTypeRegistration<String, String> registration;
    private ObjectSchema outputSchema;
    private TaskExecutionContext context;

    @BeforeEach
    void setUp() {
        valueValidator = mock(ValueValidator.class);
        taskExecutor = new TaskExecutor(valueValidator);
        attemptExecutor = mock(TaskAttemptExecutor.class);
        outputMapper = mock(TaskOutputMapper.class);
        failureClassifier = mock(TaskFailureClassifier.class);
        registration = mock(TaskTypeRegistration.class);
        outputSchema = ObjectSchema.restricted(Map.of(), false);
        context = new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1");

        when(registration.getAttemptExecutor()).thenReturn(attemptExecutor);
        when(registration.getOutputMapper()).thenReturn(outputMapper);
        when(registration.getOutputSchema()).thenReturn(outputSchema);
        when(registration.getTaskFailureClassifier()).thenReturn(failureClassifier);
    }

    @Test
    void returnsSuccessfulAttemptResult() {
        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> exampleRegistration = TestHelpers.createBasicTestRegistration(new TaskType("example", 1));

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");
        ExampleTaskInput exampleTaskInput = exampleRegistration.getInputMapper().map(resolvedInput);

        TaskAttemptExecutionResult taskAttemptExecutionResult = taskExecutor.execute(context, exampleTaskInput, exampleRegistration);

        SuccessTaskAttemptExecutionResult successAttemptResult = assertInstanceOf(SuccessTaskAttemptExecutionResult.class, taskAttemptExecutionResult);

        assertEquals(Map.of("exampleOutput", "example text executed"), successAttemptResult.getOutput());
    }

    @Test
    void passesInputAndContextToAttemptExecutor() {
        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.success("output"));
        when(outputMapper.map("output")).thenReturn(Map.of());

        taskExecutor.execute(context, "input", registration);

        verify(attemptExecutor).execute("input", context);
    }

    @Test
    void classifiesExceptionThrownByTask() {
        RuntimeException exception = new RuntimeException("task-1 failed");

        when(attemptExecutor.execute("input", context)).thenThrow(exception);

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.RETRYABLE,
                "TASK_FAILURE",
                "task-1 failed",
                RuntimeException.class.getName(),
                null
        );

        when(failureClassifier.classify("input", exception, context)).thenReturn(taskFailure);

        TaskAttemptExecutionResult taskAttemptExecutionResult = taskExecutor.execute(context, "input", registration);

        FailureTaskAttemptExecutionResult failureAttemptResult = assertInstanceOf(FailureTaskAttemptExecutionResult.class, taskAttemptExecutionResult);

        assertSame(taskFailure, failureAttemptResult.getTaskFailure());

        verify(failureClassifier).classify("input", exception, context);
        verifyNoInteractions(outputMapper);
    }

    @Test
    void classifiesFailedAttemptResult() {
        RuntimeException exception = new RuntimeException("task-1 failed");

        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.failure(exception));

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.NON_RETRYABLE,
                "TASK_FAILURE",
                "task-1 failed",
                RuntimeException.class.getName(),
                null
        );

        when(failureClassifier.classify("input", exception, context)).thenReturn(taskFailure);

        TaskAttemptExecutionResult taskAttemptExecutionResult = taskExecutor.execute(context, "input", registration);

        FailureTaskAttemptExecutionResult failureAttemptResult = assertInstanceOf(FailureTaskAttemptExecutionResult.class, taskAttemptExecutionResult);

        assertSame(taskFailure, failureAttemptResult.getTaskFailure());
    }

    @Test
    void convertsNullAttemptResultIntoFailure() {
        when(attemptExecutor.execute("input", context)).thenReturn(null);

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.NON_RETRYABLE,
                "TASK_FAILURE",
                "null result",
                WorkflowExecutionException.class.getName(),
                null
        );

        when(failureClassifier.classify(eq("input"), any(WorkflowExecutionException.class), eq(context))).thenReturn(taskFailure);

        TaskAttemptExecutionResult taskAttemptExecutionResult = taskExecutor.execute(context, "input", registration);

        assertInstanceOf(FailureTaskAttemptExecutionResult.class, taskAttemptExecutionResult);

        verify(failureClassifier).classify(eq("input"), argThat(error -> error instanceof WorkflowExecutionException && error.getMessage().contains("Task returned a null task attempt result")), eq(context));
    }

    @Test
    void returnsFailureWhenOutputMappingFails() {
        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.success("output"));

        IllegalStateException exception = new IllegalStateException("mapping failed");

        when(outputMapper.map("output")).thenThrow(exception);

        TaskAttemptExecutionResult taskAttemptExecutionResult = taskExecutor.execute(context, "input", registration);

        FailureTaskAttemptExecutionResult failureAttemptResult = assertInstanceOf(FailureTaskAttemptExecutionResult.class, taskAttemptExecutionResult);

        TaskFailure taskFailure = failureAttemptResult.getTaskFailure();

        assertEquals(TaskFailureType.ENGINE, taskFailure.getType());
        assertEquals(TaskFailurePhase.OUTPUT_MAPPING, taskFailure.getPhase());
        assertEquals(Retryability.NON_RETRYABLE, taskFailure.getRetryability());
        assertEquals("OUTPUT_MAPPING_FAILURE", taskFailure.getCode());
        assertEquals(IllegalStateException.class.getName(), taskFailure.getExceptionType());

        verifyNoInteractions(valueValidator);
    }

    @Test
    void returnsFailureWhenOutputValidationFails() {
        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.success("output"));

        Map<String, Object> mappedOutput = Map.of("output field", "illegal value");
        when(outputMapper.map("output")).thenReturn(mappedOutput);

        IllegalArgumentException exception = new IllegalArgumentException("invalid output");

        doThrow(exception).when(valueValidator).validate("task-1.output", mappedOutput, outputSchema);

        TaskAttemptExecutionResult taskAttemptExecutionResultresult = taskExecutor.execute(context, "input", registration);

        FailureTaskAttemptExecutionResult failureAttemptResult = assertInstanceOf(FailureTaskAttemptExecutionResult.class, taskAttemptExecutionResultresult);

        TaskFailure taskFailure = failureAttemptResult.getTaskFailure();

        assertEquals(TaskFailureType.ENGINE, taskFailure.getType());
        assertEquals(TaskFailurePhase.OUTPUT_VALIDATION, taskFailure.getPhase());
        assertEquals(Retryability.NON_RETRYABLE, taskFailure.getRetryability());
        assertEquals("OUTPUT_VALIDATION_FAILURE", taskFailure.getCode());
        assertEquals(IllegalArgumentException.class.getName(), taskFailure.getExceptionType());
        assertEquals(mappedOutput, taskFailure.getDetails());
    }

    @Test
    void doesNotMapOrValidateOutputWhenTaskFails() {
        RuntimeException exception = new RuntimeException("task-1 failed");

        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.failure(exception));

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.RETRYABLE,
                "TASK_FAILURE",
                "task-1 failed",
                RuntimeException.class.getName(),
                null
        );

        when(failureClassifier.classify("input", exception, context)).thenReturn(taskFailure);

        taskExecutor.execute(context, "input", registration);

        verifyNoInteractions(outputMapper);
        verifyNoInteractions(valueValidator);
    }

    @Test
    void validatesOutputUsingTaskOutputPath() {
        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.success("output"));

        Map<String, Object> mappedOutput = Map.of();

        when(outputMapper.map("output")).thenReturn(mappedOutput);

        taskExecutor.execute(context, "input", registration);

        verify(valueValidator).validate("task-1.output", mappedOutput, outputSchema);
    }

    // I definitely might change this in the future
    // The change would classify it as a specific type of error instead of letting the exception get raised to the worker
    @Test
    void propagatesFailureClassifierException() {
        RuntimeException taskAttemptException = new RuntimeException("task-1 failed");

        when(attemptExecutor.execute("input", context)).thenReturn(TaskAttemptResult.failure(taskAttemptException));

        IllegalStateException failureClassifierException = new IllegalStateException("classifier failed");

        when(failureClassifier.classify("input", taskAttemptException, context)).thenThrow(failureClassifierException);

        IllegalStateException raisedException = assertThrows(IllegalStateException.class, () -> taskExecutor.execute(context, "input", registration));

        assertSame(failureClassifierException, raisedException);
    }
}