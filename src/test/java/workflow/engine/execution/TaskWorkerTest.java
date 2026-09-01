package workflow.engine.execution;

import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.policy.RetryDelayCalculator;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.resolution.TaskInputResolver;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.TaskAttemptSnapshot;
import workflow.engine.state.TaskAttemptSnapshotResult;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.support.MutableClock;
import workflow.engine.support.TestHelpers;
import workflow.engine.support.implementations.basic.ExampleTaskInput;
import workflow.engine.support.implementations.basic.ExampleTaskOutput;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;

class TaskWorkerTest {
    private final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    private final MutableClock clock = new MutableClock(currentTime, ZoneOffset.UTC);
    private ExecutionStateManager stateManager;
    private WorkflowWakeUpService workflowWakeUpService;
    private AttemptHeartbeatService heartbeatService;
    private TaskInputResolver inputResolver;
    private ValueValidator valueValidator;
    private TaskExecutor taskExecutor;
    private TaskRegistry taskRegistry;
    private RetryDelayCalculator retryDelayCalculator;
    private AttemptLeaseController leaseController;

    @BeforeEach
    void setUp() {
        stateManager = mock(ExecutionStateManager.class);
        workflowWakeUpService = mock(WorkflowWakeUpService.class);
        heartbeatService = mock(AttemptHeartbeatService.class);
        inputResolver = mock(TaskInputResolver.class);
        valueValidator = mock(ValueValidator.class);
        taskExecutor = mock(TaskExecutor.class);
        taskRegistry = mock(TaskRegistry.class);
        retryDelayCalculator = mock(RetryDelayCalculator.class);
        leaseController = mock(AttemptLeaseController.class);
    }

    @Test
    void marksAttemptSucceededWhenTaskSucceeds() {

        TaskType taskType = new TaskType("example", 1);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.none());

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        Map<String, Object> output = Map.of("exampleOutput", "example text executed");

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(resolvedInput);
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new SuccessTaskAttemptExecutionResult(output));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(false, currentTime.plusSeconds(30), 2));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptSucceeded(anyString(), eq("worker-1"), eq(output), eq(currentTime), anyLong(), eq(2L));
    }

    @Test
    void permanentlyFailsAttemptWhenInputResolutionFails() {
        TaskType taskType = new TaskType("example", 1);

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.none());
        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenThrow(new RuntimeException("resolution failed"));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptPermanentlyFailed(anyString(), eq("worker-1"), argThat(failure -> failure.getPhase() == TaskFailurePhase.INPUT_RESOLUTION), eq(currentTime), anyLong(), anyLong());

        verifyNoInteractions(taskExecutor);
        verifyNoInteractions(heartbeatService);
    }

    @Test
    void permanentlyFailsAttemptWhenInputValidationFails() {
        TaskType taskType = new TaskType("example", 1);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.none());
        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(resolvedInput);
        doReturn(registration).when(taskRegistry).getRegistration(taskType);

        doThrow(new WorkflowExecutionException("invalid input")).when(valueValidator).validate(eq("task-1.input"), eq(resolvedInput), eq(registration.getInputSchema()));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptPermanentlyFailed(anyString(), eq("worker-1"), argThat(failure -> failure.getPhase() == TaskFailurePhase.INPUT_VALIDATION), eq(currentTime), anyLong(), anyLong());

        verifyNoInteractions(taskExecutor);
        verifyNoInteractions(heartbeatService);
    }

    @Test
    void permanentlyFailsAttemptWhenInputMappingFails() {
        TaskType taskType = new TaskType("example", 1);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = mock(TaskTypeRegistration.class);

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.none());
        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(resolvedInput);
        doReturn(registration).when(taskRegistry).getRegistration(taskType);

        when(registration.getInputMapper()).thenReturn(
                new TaskInputMapper<ExampleTaskInput>() {
                    @Override
                    public ExampleTaskInput map(Map<String, Object> inputMap) {
                        throw new RuntimeException("mapping failed");
                    }
                }
        );

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptPermanentlyFailed(anyString(), eq("worker-1"), argThat(failure -> failure.getPhase() == TaskFailurePhase.INPUT_MAPPING), eq(currentTime), anyLong(), anyLong());

        verifyNoInteractions(taskExecutor);
        verifyNoInteractions(heartbeatService);
    }

    @Test
    void doesNotMarkAttemptSucceededAfterOwnershipIsLost() {
        TaskType taskType = new TaskType("example", 1);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.none());
        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);
        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(resolvedInput);
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);

        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new SuccessTaskAttemptExecutionResult(Map.of("exampleOutput", "example text executed")));

        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(true, currentTime.plusSeconds(30), 2));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager, never()).tryMarkAttemptSucceeded(anyString(), anyString(), anyMap(), any(), anyLong(), anyLong());
    }

    @Test
    void marksAttemptWaitingForRetryWhenTaskFailsRetryably() {
        TaskType taskType = new TaskType("example", 1);

        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, retryPolicy);

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.RETRYABLE,
                "EXAMPLE_FAILURE",
                "Example failure",
                RuntimeException.class.getName(),
                null
        );

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(Map.of("exampleInput", "example text"));
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(false, currentTime.plusSeconds(30), 2));
        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));

        TaskRunSnapshot retryTaskRun = mock(TaskRunSnapshot.class);

        when(retryTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(retryTaskRun.getNextAttemptTime()).thenReturn(currentTime.plusSeconds(10));

        when(stateManager.tryMarkAttemptWaitingForRetry(anyString(), eq("worker-1"), eq(taskFailure), eq(currentTime), eq(currentTime.plusSeconds(10)), anyLong(), eq(2L))).thenReturn(Optional.of(retryTaskRun));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptWaitingForRetry(anyString(), eq("worker-1"), eq(taskFailure), eq(currentTime), eq(currentTime.plusSeconds(10)), anyLong(), eq(2L));

        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", currentTime.plusSeconds(10));
    }

    @Test
    void permanentlyFailsRetryableFailureOnLastAttempt() throws Exception {
        TaskType taskType = new TaskType("example", 1);

        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, retryPolicy);

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(4, 3);

        TaskRunSnapshot recordedInputTaskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot recordedInputTaskAttempt = mock(TaskAttemptSnapshot.class);

        when(recordedInputTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(recordedInputTaskRun.getTaskId()).thenReturn("task-1");
        when(recordedInputTaskRun.getIdempotencyKey()).thenReturn("workflow-run-1:task-1");
        when(recordedInputTaskRun.getFailedExecutionCount()).thenReturn(3);
        when(recordedInputTaskRun.getVersion()).thenReturn(2L);

        when(recordedInputTaskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(recordedInputTaskAttempt.getAttemptNumber()).thenReturn(4);
        when(recordedInputTaskAttempt.getVersion()).thenReturn(2L);

        TaskAttemptSnapshotResult resolvedInputRecordingResult = new TaskAttemptSnapshotResult(recordedInputTaskRun, recordedInputTaskAttempt);

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.RETRYABLE,
                "EXAMPLE_FAILURE",
                "Example failure",
                RuntimeException.class.getName(),
                null
        );

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(Map.of("exampleInput", "example text"));
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(false, currentTime.plusSeconds(30), 3));
        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));

        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));

        when(retryDelayCalculator.calculate(retryPolicy, 3)).thenReturn(Duration.ofSeconds(10));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptPermanentlyFailed(eq("attempt-1"), eq("worker-1"), eq(taskFailure), eq(currentTime), eq(2L), eq(3L));

        verify(stateManager, never()).tryMarkAttemptWaitingForRetry(anyString(), anyString(), any(), any(), any(), anyLong(), anyLong());

        verifyNoInteractions(workflowWakeUpService);
    }

    @Test
    void permanentlyFailsNonRetryableFailureOnce() throws Exception {
        TaskType taskType = new TaskType("example", 1);

        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, retryPolicy);

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.NON_RETRYABLE,
                "EXAMPLE_FAILURE",
                "Example failure",
                RuntimeException.class.getName(),
                null
        );

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(Map.of("exampleInput", "example text"));
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(false, currentTime.plusSeconds(30), 3));

        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));
        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager, times(1)).tryMarkAttemptPermanentlyFailed(eq("attempt-1"), eq("worker-1"), eq(taskFailure), eq(currentTime), eq(2L), eq(3L));
        verify(stateManager, never()).tryMarkAttemptWaitingForRetry(anyString(), anyString(), any(), any(), any(), anyLong(), anyLong());
    }

    @Test
    void retriesFailureWithUnknownRetryability() throws Exception {
        TaskType taskType = new TaskType("example", 1);

        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, retryPolicy);

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        TaskFailure taskFailure = new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.UNKNOWN,
                "EXAMPLE_FAILURE",
                "Example failure",
                RuntimeException.class.getName(),
                null
        );

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(Map.of("exampleInput", "example text"));
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(false, currentTime.plusSeconds(30), 3));
        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));


        when(taskExecutor.execute(any(), any(), eq(registration))).thenReturn(new FailureTaskAttemptExecutionResult(taskFailure));
        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));

        TaskRunSnapshot retryTaskRun = mock(TaskRunSnapshot.class);

        when(retryTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(retryTaskRun.getNextAttemptTime()).thenReturn(currentTime.plusSeconds(10));

        when(stateManager.tryMarkAttemptWaitingForRetry(eq("attempt-1"), eq("worker-1"), eq(taskFailure), eq(currentTime), eq(currentTime.plusSeconds(10)), eq(2L), eq(3L))).thenReturn(Optional.of(retryTaskRun));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager).tryMarkAttemptWaitingForRetry("attempt-1", "worker-1", taskFailure, currentTime, currentTime.plusSeconds(10), 2L, 3L);
        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", currentTime.plusSeconds(10));
        verify(stateManager, never()).tryMarkAttemptPermanentlyFailed(anyString(), anyString(), any(), any(), anyLong(), anyLong());
    }

    @Test
    void doesNotExecuteTaskWhenRecordingResolvedInputConflicts() throws Exception {
        TaskType taskType = new TaskType("example", 1);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        doReturn(registration).when(taskRegistry).getRegistration(any());

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.none());

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(resolvedInput);

        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.empty());

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verifyNoInteractions(heartbeatService);
        verifyNoInteractions(taskExecutor);

        verify(stateManager, never()).tryMarkAttemptSucceeded(anyString(), anyString(), anyMap(), any(), anyLong(), anyLong());
    }

    @Test
    void reusesResolvedInputOnRetry() throws Exception {
        TaskType taskType = new TaskType("example", 1);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        doReturn(registration).when(taskRegistry).getRegistration(any());

        CompiledTask compiledTask = createCompiledTask(taskType, RetryPolicy.fixedDelay(3, 1000));

        Map<String, Object> originalResolvedInput = Map.of("exampleInput", "original text");

        TaskRunSnapshot taskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot taskAttempt = mock(TaskAttemptSnapshot.class);

        when(taskRun.getWorkflowRunId()).thenReturn("workflow-run-1");

        when(taskRun.getTaskId()).thenReturn("task-1");
        when(taskRun.getIdempotencyKey()).thenReturn("workflow-run-1:task-1");
        when(taskRun.getVersion()).thenReturn(1L);
        when(taskRun.getResolvedInput()).thenReturn(originalResolvedInput);

        when(taskAttempt.getAttemptId()).thenReturn("attempt-2");
        when(taskAttempt.getAttemptNumber()).thenReturn(2);
        when(taskAttempt.getVersion()).thenReturn(1L);

        TaskAttemptSnapshotResult claimedTask = new TaskAttemptSnapshotResult(taskRun, taskAttempt);

        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.empty());

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(inputResolver, never()).resolve(any(CompiledTaskInput.class), anyString());

        verify(stateManager).tryRecordResolvedInput(eq("workflow-run-1"), eq("task-1"), eq("attempt-2"), eq(originalResolvedInput), eq(1L), eq(1L));
    }

    @Test
    void stopsHeartbeatWhenTaskExecutorThrows() throws Exception {
        TaskType taskType = new TaskType("example", 1);

        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, retryPolicy);

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(Map.of("exampleInput", "example text"));
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenThrow(new RuntimeException("unexpected failure"));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(false, currentTime.plusSeconds(30), 2));
        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));

        TaskRunSnapshot retryTaskRun = mock(TaskRunSnapshot.class);

        when(retryTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(retryTaskRun.getNextAttemptTime()).thenReturn(currentTime.plusSeconds(10));

        when(stateManager.tryMarkAttemptWaitingForRetry(anyString(), anyString(), any(), any(), any(), anyLong(), anyLong())).thenReturn(Optional.of(retryTaskRun));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(leaseController).stopAndGetFinalResult();
    }

    @Test
    void doesNotRecordExecutorFailureAfterOwnershipIsLost(){
        TaskType taskType = new TaskType("example", 1);

        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> registration = TestHelpers.createBasicTestRegistration(taskType);

        CompiledTask compiledTask = createCompiledTask(taskType, retryPolicy);

        TaskAttemptSnapshotResult claimedTask = createClaimedTask(1, 0);

        TaskAttemptSnapshotResult resolvedInputRecordingResult = createRecordedInputResult();

        when(inputResolver.resolve(compiledTask.getCompiledTaskInput(), "workflow-run-1")).thenReturn(Map.of("exampleInput", "example text"));
        doReturn(registration).when(taskRegistry).getRegistration(taskType);
        when(stateManager.tryRecordResolvedInput(anyString(), anyString(), anyString(), anyMap(), anyLong(), anyLong())).thenReturn(Optional.of(resolvedInputRecordingResult));
        when(heartbeatService.start(any())).thenReturn(leaseController);
        when(taskExecutor.execute(any(), any(), eq(registration))).thenThrow(new RuntimeException("unexpected failure"));
        when(leaseController.stopAndGetFinalResult()).thenReturn(new AttemptLeaseFinalResult(true, currentTime, 2));

        TaskWorker worker = new TaskWorker(stateManager, workflowWakeUpService, heartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, retryDelayCalculator, clock);

        worker.executeClaimedTask(compiledTask, claimedTask);

        verify(stateManager, never()).tryMarkAttemptWaitingForRetry(anyString(), anyString(), any(), any(), any(), anyLong(), anyLong());

        verify(stateManager, never()).tryMarkAttemptPermanentlyFailed(anyString(), anyString(), any(), any(), anyLong(), anyLong());
    }

    private CompiledTask createCompiledTask(TaskType taskType, RetryPolicy retryPolicy) {
        CompiledTaskInput compiledTaskInput = mock(CompiledTaskInput.class);

        return new CompiledTask("task-1", taskType, compiledTaskInput, retryPolicy, null, false);
    }

    private TaskAttemptSnapshotResult createClaimedTask(int attemptNumber, int failedExecutionCount) {
        TaskRunSnapshot taskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot taskAttempt = mock(TaskAttemptSnapshot.class);

        when(taskRun.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(taskRun.getTaskId()).thenReturn("task-1");
        when(taskRun.getIdempotencyKey()).thenReturn("workflow-run-1:task-1");
        when(taskRun.getVersion()).thenReturn(1L);
        when(taskRun.getResolvedInput()).thenReturn(null);
        when(taskRun.getFailedExecutionCount()).thenReturn(failedExecutionCount);

        when(taskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(taskAttempt.getWorkerId()).thenReturn("worker-1");
        when(taskAttempt.getAttemptNumber()).thenReturn(attemptNumber);
        when(taskAttempt.getVersion()).thenReturn(1L);

        return new TaskAttemptSnapshotResult(taskRun, taskAttempt);
    }

    private TaskAttemptSnapshotResult createRecordedInputResult() {
        TaskRunSnapshot taskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot taskAttempt = mock(TaskAttemptSnapshot.class);

        when(taskRun.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(taskRun.getTaskId()).thenReturn("task-1");
        when(taskRun.getIdempotencyKey()).thenReturn("workflow-run-1:task-1");
        when(taskRun.getVersion()).thenReturn(2L);
        when(taskRun.getFailedExecutionCount()).thenReturn(1);

        when(taskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(taskAttempt.getAttemptNumber()).thenReturn(2);
        when(taskAttempt.getVersion()).thenReturn(2L);

        return new TaskAttemptSnapshotResult(taskRun, taskAttempt);
    }
}