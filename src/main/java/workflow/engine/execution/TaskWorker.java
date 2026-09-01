package workflow.engine.execution;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.time.Clock;
import java.util.Optional;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.policy.RetryDelayCalculator;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.resolution.TaskInputResolver;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.TaskAttemptSnapshot;
import workflow.engine.state.TaskAttemptSnapshotResult;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;

public class TaskWorker {
    private final ExecutionStateManager stateManager;
    private final WorkflowWakeUpService workflowWakeUpService;
    private final AttemptHeartbeatService attemptHeartbeatService;
    private final TaskInputResolver inputResolver;
    private final ValueValidator valueValidator;
    private final TaskExecutor taskExecutor;
    private final TaskRegistry taskRegistry;
    private final RetryDelayCalculator retryDelayCalculator;
    private final Clock clock;

    public TaskWorker(ExecutionStateManager stateManager, WorkflowWakeUpService workflowWakeUpService, AttemptHeartbeatService attemptHeartbeatService, TaskInputResolver inputResolver, ValueValidator valueValidator, TaskExecutor taskExecutor, TaskRegistry taskRegistry, RetryDelayCalculator retryDelayCalculator, Clock clock) {
        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (workflowWakeUpService == null) {
            throw new IllegalArgumentException("Workflow wake up service cannot be null");
        }

        if (attemptHeartbeatService == null) {
            throw new IllegalArgumentException("Attempt heartbeat service cannot be null");
        }

        if (inputResolver == null) {
            throw new IllegalArgumentException("Task input resolver cannot be null");
        }

        if (valueValidator == null) {
            throw new IllegalArgumentException("Value validator cannot be null");
        }

        if (taskExecutor == null) {
            throw new IllegalArgumentException("Task executor cannot be null");
        }

        if (taskRegistry == null) {
            throw new IllegalArgumentException("Task registry cannot be null");
        }

        if (retryDelayCalculator == null) {
            throw new IllegalArgumentException("Retry delay calculator cannot be null");
        }

        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        this.stateManager = stateManager;
        this.workflowWakeUpService = workflowWakeUpService;
        this.attemptHeartbeatService = attemptHeartbeatService;
        this.inputResolver = inputResolver;
        this.valueValidator = valueValidator;
        this.taskExecutor = taskExecutor;
        this.taskRegistry = taskRegistry;
        this.retryDelayCalculator = retryDelayCalculator;
        this.clock = clock;
    }

    public void executeClaimedTask(CompiledTask compiledTask, TaskAttemptSnapshotResult claimedTask) {
        if (claimedTask == null) {
            throw new IllegalArgumentException("Claimed task cannot be null");
        }

        Instant currentTime = clock.instant();

        TaskRunSnapshot claimedTaskRun = claimedTask.getTaskRunSnapshot();

        TaskAttemptSnapshot claimedTaskAttempt = claimedTask.getTaskAttemptSnapshot();

        long claimedTaskRunVersion = claimedTaskRun.getVersion();
        long claimedTaskAttemptVersion = claimedTaskAttempt.getVersion();

        String workflowRunId = claimedTaskRun.getWorkflowRunId();
        String attemptId = claimedTaskAttempt.getAttemptId();
        String workerId = claimedTaskAttempt.getWorkerId();

        if (compiledTask == null) {
            TaskFailure missingCompiledTaskFailure = new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.ENGINE_CONFIGURATION, Retryability.NON_RETRYABLE, "MISSING_COMPILED_TASK", "Compiled task input was null", null, null);

            stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, missingCompiledTaskFailure, currentTime, claimedTaskRunVersion, claimedTaskAttemptVersion);

            return;
        }

        Map<String, Object> resolvedInput;

        try {
            Map<String, Object> currentResolvedInput = claimedTaskRun.getResolvedInput();
            if (currentResolvedInput != null) {
                resolvedInput = currentResolvedInput;
            } else {
                resolvedInput = inputResolver.resolve(compiledTask.getCompiledTaskInput(), workflowRunId);
            }
        } catch (Exception exception) {
            TaskFailure inputResolutionFailure = new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.INPUT_RESOLUTION, Retryability.NON_RETRYABLE, "INPUT_RESOLUTION_FAILURE", "Compiled input could not be resolved", exception.getClass().getName(), null);

            stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, inputResolutionFailure, currentTime, claimedTaskRunVersion, claimedTaskAttemptVersion);

            return;
        }

        TaskType taskType = compiledTask.getType();

        TaskTypeRegistration<?, ?> registration = taskRegistry.getRegistration(taskType);

        executeTypedTask(compiledTask, claimedTask, resolvedInput, registration, currentTime);
    }

    private <I, O> void executeTypedTask(CompiledTask compiledTask, TaskAttemptSnapshotResult claimedTask, Map<String, Object> resolvedInput, TaskTypeRegistration<I, O> registration, Instant currentTime) {
        TaskRunSnapshot claimedTaskRun = claimedTask.getTaskRunSnapshot();
        TaskAttemptSnapshot claimedTaskAttempt = claimedTask.getTaskAttemptSnapshot();

        String workflowRunId = claimedTaskRun.getWorkflowRunId();
        String taskId = claimedTaskRun.getTaskId();
        String attemptId = claimedTaskAttempt.getAttemptId();
        String workerId = claimedTaskAttempt.getWorkerId();

        long claimedTaskRunVersion = claimedTaskRun.getVersion();
        long claimedTaskAttemptVersion = claimedTaskAttempt.getVersion();

        RetryPolicy retryPolicy = compiledTask.getRetryPolicy();

        try {
            valueValidator.validate(taskId + ".input", resolvedInput, registration.getInputSchema());
        } catch (WorkflowExecutionException exception) {
            TaskFailure inputValidationFailure = new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.INPUT_VALIDATION, Retryability.NON_RETRYABLE, "INPUT_VALIDATION_FAILURE", "Input validation failed for task '" + taskId + "'", exception.getClass().getName(), resolvedInput);

            stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, inputValidationFailure, currentTime, claimedTaskRunVersion, claimedTaskAttemptVersion);

            return;
        }


        I mappedInput;

        try {
            mappedInput = registration.getInputMapper().map(resolvedInput);
        } catch (Exception exception) {
            TaskFailure inputMappingFailure = new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.INPUT_MAPPING, Retryability.NON_RETRYABLE, "INPUT_MAPPING_FAILURE", "Engine failed to map resolved task input", exception.getClass().getName(), resolvedInput);

            stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, inputMappingFailure, currentTime, claimedTaskRunVersion, claimedTaskAttemptVersion);

            return;
        }

        Optional<TaskAttemptSnapshotResult> optionalRecordResolvedInputResult;

        try {
            optionalRecordResolvedInputResult = stateManager.tryRecordResolvedInput(workflowRunId, taskId, attemptId, resolvedInput, claimedTaskRunVersion, claimedTaskAttempt.getVersion());
        } catch (RuntimeException exception) {
            return;
        }

        if (optionalRecordResolvedInputResult.isEmpty()) {
            return;
        }

        TaskAttemptSnapshotResult recordResolvedInputResult = optionalRecordResolvedInputResult.get();

        TaskAttemptSnapshot resolvedInputTaskAttemptSnapshot = recordResolvedInputResult.getTaskAttemptSnapshot();

        TaskRunSnapshot resolvedInputTaskRunSnapshot = recordResolvedInputResult.getTaskRunSnapshot();

        long resolvedInputTaskRunVersion = resolvedInputTaskRunSnapshot.getVersion();

        int failedExecutionCount = resolvedInputTaskRunSnapshot.getFailedExecutionCount();
        int attemptNumber = resolvedInputTaskAttemptSnapshot.getAttemptNumber();
        int maxAttempts = retryPolicy.getMaxAttempts();

        AttemptLeaseController attemptLeaseController = attemptHeartbeatService.start(resolvedInputTaskAttemptSnapshot);

        TaskAttemptExecutionResult taskAttemptExecutionResult;

        try {
            taskAttemptExecutionResult = taskExecutor.execute(new TaskExecutionContext(workflowRunId, taskId, attemptId, attemptNumber, resolvedInputTaskRunSnapshot.getIdempotencyKey()), mappedInput, registration);
        } catch (Exception exception) {
            TaskFailure unclassifiedTaskExecutorFailure = new TaskFailure(TaskFailureType.TASK, TaskFailurePhase.TASK_EXECUTION, Retryability.RETRYABLE, "UNCLASSIFIED_TASK_EXECUTOR_FAILURE", "Task executor unexpectedly threw an error", exception.getClass().getName(), null);

            Instant failureTime = clock.instant();

            Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, failedExecutionCount);

            AttemptLeaseFinalResult executionFailureLeaseFinalResult = attemptLeaseController.stopAndGetFinalResult();

            if (executionFailureLeaseFinalResult.isOwnershipLost()) {
                return;
            }

            if (failedExecutionCount + 1 < maxAttempts) {
                Optional<TaskRunSnapshot> optionalMarkedRetryTaskRun = stateManager.tryMarkAttemptWaitingForRetry(attemptId, workerId, unclassifiedTaskExecutorFailure, failureTime, failureTime.plus(retryDelay), resolvedInputTaskRunVersion, attemptLeaseController.getLatestAttemptVersion());

                if (optionalMarkedRetryTaskRun.isPresent()) {
                    TaskRunSnapshot markedRetryTaskRun = optionalMarkedRetryTaskRun.get();

                    workflowWakeUpService.requestScheduledAdvance(markedRetryTaskRun.getWorkflowRunId(), markedRetryTaskRun.getNextAttemptTime());
                } else {
                    return;
                }
            } else {
                stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, unclassifiedTaskExecutorFailure, failureTime, resolvedInputTaskRunVersion, attemptLeaseController.getLatestAttemptVersion());
            }

            return;
        }

        Instant completionTime = clock.instant();

        AttemptLeaseFinalResult attemptLeaseFinalResult = attemptLeaseController.stopAndGetFinalResult();

        if (attemptLeaseFinalResult.isOwnershipLost()) {
            return;
        }

        long finalRenewalVersion = attemptLeaseFinalResult.getAttemptVersion();

        if (taskAttemptExecutionResult instanceof SuccessTaskAttemptExecutionResult) {
            stateManager.tryMarkAttemptSucceeded(attemptId, workerId, ((SuccessTaskAttemptExecutionResult) taskAttemptExecutionResult).getOutput(), completionTime, resolvedInputTaskRunVersion, finalRenewalVersion);
        } else if (taskAttemptExecutionResult instanceof FailureTaskAttemptExecutionResult){
            TaskFailure taskExecutionFailure = ((FailureTaskAttemptExecutionResult) taskAttemptExecutionResult).getTaskFailure();

            Retryability retryability = taskExecutionFailure.getRetryability();

            Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, claimedTaskAttempt.getAttemptNumber());

            switch (retryability) {
                case RETRYABLE, UNKNOWN:
                    if (failedExecutionCount + 1 < maxAttempts) {
                        Optional<TaskRunSnapshot> optionalMarkedRetryTaskRun = stateManager.tryMarkAttemptWaitingForRetry(attemptId, workerId, taskExecutionFailure, completionTime, completionTime.plus(retryDelay), resolvedInputTaskRunVersion, finalRenewalVersion);

                        if (optionalMarkedRetryTaskRun.isPresent()) {
                            TaskRunSnapshot markedRetryTaskRun = optionalMarkedRetryTaskRun.get();

                            workflowWakeUpService.requestScheduledAdvance(markedRetryTaskRun.getWorkflowRunId(), markedRetryTaskRun.getNextAttemptTime());
                        } else {
                            return;
                        }
                    } else {
                        stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, taskExecutionFailure, completionTime, resolvedInputTaskRunVersion, finalRenewalVersion);
                    }

                    break;
                case NON_RETRYABLE:
                    stateManager.tryMarkAttemptPermanentlyFailed(attemptId, workerId, taskExecutionFailure, completionTime, resolvedInputTaskRunVersion, finalRenewalVersion);
                    break;
                default:
                    throw new IllegalStateException("Unrecognized retryability: " + retryability);
            }
        }

        return;
    }
}