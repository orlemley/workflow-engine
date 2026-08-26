package workflow.engine.execution;

import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledTaskCondition;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.policy.RetryDelayCalculator;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.policy.TaskLeasePolicy;
import workflow.engine.resolution.TaskInputResolver;
import workflow.engine.state.*;
import workflow.engine.task.ConditionOperator;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.RejectedExecutionException;

public class TaskScheduler {
    private final Clock clock;
    private final String schedulerId;
    private final TaskLeasePolicy attemptLeasePolicy;
    private final TaskLeasePolicy successorProcessingLeasePolicy;
    private final RetryDelayCalculator retryDelayCalculator;
    private final ConditionEvaluator conditionEvaluator;
    private final TaskInputResolver taskInputResolver;
    private final ExecutionStateManager stateManager;
    private final WorkflowWakeUpService workflowWakeUpService;
    private final TaskDispatcher taskDispatcher;

    public TaskScheduler(Clock clock, String schedulerId, TaskLeasePolicy attemptLeasePolicy, TaskLeasePolicy successorProcessingLeasePolicy, RetryDelayCalculator retryDelayCalculator,ConditionEvaluator conditionEvaluator, TaskInputResolver taskInputResolver, ExecutionStateManager stateManager, WorkflowWakeUpService workflowWakeUpService, TaskDispatcher taskDispatcher) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        if (attemptLeasePolicy == null) {
            throw new IllegalArgumentException("Attempt lease policy cannot be null");
        }

        if (successorProcessingLeasePolicy == null) {
            throw new IllegalArgumentException("Successor processing lease policy cannot be null");
        }

        if (retryDelayCalculator == null) {
            throw new IllegalArgumentException("Retry delay calculator cannot be null");
        }

        if (conditionEvaluator == null) {
            throw new IllegalArgumentException("Condition evaluator cannot be null");
        }

        if (taskInputResolver == null) {
            throw new IllegalArgumentException("Task input resolver cannot be null");
        }

        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (workflowWakeUpService == null) {
            throw new IllegalArgumentException("Workflow wake up service cannot be null");
        }

        if (taskDispatcher == null) {
            throw new IllegalArgumentException("Task dispatcher cannot be null");
        }

        this.clock = clock;
        this.schedulerId = schedulerId;
        this.attemptLeasePolicy = attemptLeasePolicy;
        this.successorProcessingLeasePolicy = successorProcessingLeasePolicy;
        this.retryDelayCalculator = retryDelayCalculator;
        this.conditionEvaluator = conditionEvaluator;
        this.taskInputResolver = taskInputResolver;
        this.stateManager = stateManager;
        this.workflowWakeUpService = workflowWakeUpService;
        this.taskDispatcher = taskDispatcher;
    }

    public WorkflowRunSnapshot advanceWorkflow(String workflowRunId) {
        WorkflowRunSnapshot initialWorkflowRun = stateManager.getWorkflowRun(workflowRunId);

        String compiledWorkflowId = initialWorkflowRun.getCompiledWorkflowId();

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = stateManager.getCompiledWorkflow(compiledWorkflowId);
        CompiledWorkflow compiledWorkflow = compiledWorkflowSnapshot.getCompiledWorkflow();

        int consecutiveStartFailures = 0;

        while (true) {
            Instant currentTime = clock.instant();

            Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt(workflowRunId);

            if (optionalExpiredAttemptResult.isPresent()) {
                ExpiredAttemptResult expiredAttemptResult = optionalExpiredAttemptResult.get();

                TaskRunSnapshot expiredAttemptTaskRunSnapshot = expiredAttemptResult.getTaskRunSnapshot();
                TaskAttemptSnapshot expiredAttemptSnapshot = expiredAttemptResult.getTaskAttemptSnapshot();

                String expiredAttemptCompiledWorkflowId = expiredAttemptResult.getCompiledWorkflowId();

                CompiledWorkflowSnapshot expiredAttemptCompiledWorkflowSnapshot = stateManager.getCompiledWorkflow(expiredAttemptCompiledWorkflowId);

                String expiredAttemptTaskId = expiredAttemptSnapshot.getTaskId();
                String expiredAttemptId = expiredAttemptSnapshot.getAttemptId();

                CompiledTask expiredAttemptCompiledTask = expiredAttemptCompiledWorkflowSnapshot.getCompiledWorkflow().getCompiledTasks().get(expiredAttemptSnapshot.getTaskId());

                if (expiredAttemptCompiledTask == null) {
                    throw new IllegalStateException("Compiled task is null for task '" + expiredAttemptTaskId + "' with expired attempt '" + expiredAttemptId + "'");
                }

                RetryPolicy retryPolicy = expiredAttemptCompiledTask.getRetryPolicy();

                TaskFailure attemptRecoveryFailure = new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.LEASE_RECOVERY, Retryability.RETRYABLE, "EXPIRED_ATTEMPT_LEASE_FAILURE", "Task '" + expiredAttemptTaskId + "' attempt '" + expiredAttemptId + "' lease expired and needed to be recovered", null, null);

                long expiredAttemptTaskRunVersion = expiredAttemptTaskRunSnapshot.getVersion();
                long expiredAttemptVersion = expiredAttemptSnapshot.getVersion();

                int attemptNumber = expiredAttemptSnapshot.getAttemptNumber();

                Instant completionTime = clock.instant();
                Duration retryDelay = retryDelayCalculator.calculate(retryPolicy, attemptNumber);
                Instant nextAttemptTime = completionTime.plus(retryDelay);

                Optional<TaskAttemptSnapshotResult> optionalAttemptRecoveryResult;

                if (attemptNumber < retryPolicy.getMaxAttempts()) {
                    optionalAttemptRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(expiredAttemptId, attemptRecoveryFailure, completionTime, nextAttemptTime, expiredAttemptTaskRunVersion, expiredAttemptVersion);

                    workflowWakeUpService.requestScheduledAdvance(workflowRunId, nextAttemptTime);
                } else {
                    optionalAttemptRecoveryResult = stateManager.tryRecoverExpiredAttemptForPermanentFailure(expiredAttemptId, attemptRecoveryFailure, completionTime, expiredAttemptTaskRunVersion, expiredAttemptVersion);
                }

                if (optionalAttemptRecoveryResult.isPresent()) {
                    continue;
                } else {
                    continue;
                }
            }

            Optional<TaskRunSnapshot> optionalExpiredSuccessorProcessingResult = stateManager.findNextExpiredSuccessorProcessing(workflowRunId);

            if (optionalExpiredSuccessorProcessingResult.isPresent()) {
                TaskRunSnapshot expiredSuccessorProcessingResult = optionalExpiredSuccessorProcessingResult.get();

                Optional<TaskRunSnapshot> optionalSuccessorProcessingRecoveryResult = stateManager.tryRecoverSuccessorProcessing(workflowRunId, expiredSuccessorProcessingResult.getTaskId(), expiredSuccessorProcessingResult.getVersion());

                if (optionalSuccessorProcessingRecoveryResult.isPresent()) {
                    continue;
                } else {
                    continue;
                }
            }

            WorkflowRunSnapshot workflowRun = stateManager.getWorkflowRun(workflowRunId);

            WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();

            if (workflowRunStatus == WorkflowRunStatus.CREATED) {
                Optional<WorkflowRunSnapshot> optionalWorkflowRun = stateManager.tryStartWorkflowRun(workflowRunId, currentTime, workflowRun.getVersion());

                if (optionalWorkflowRun.isEmpty()) {
                    consecutiveStartFailures++;

                    if (consecutiveStartFailures >= 10) {
                        throw new IllegalStateException("Workflow run + '" + workflowRunId + "' failed to start " + consecutiveStartFailures + " times in a row");
                    }

                    continue;
                }

                consecutiveStartFailures = 0;

                continue;
            }

            if (workflowRunStatus == WorkflowRunStatus.RUNNING) {
                initializeRootTasks(workflowRunId, compiledWorkflow, currentTime);

                Optional<TaskRunSnapshot> optionalRetryPromotionResult = stateManager.tryPromoteNextEligibleRetry(workflowRunId, currentTime);

                if (optionalRetryPromotionResult.isPresent()) {
                    continue;
                }

                Optional<TaskRunSnapshot> optionalReadyTask = stateManager.findNextReadyTask(workflowRunId);

                if (optionalReadyTask.isPresent()) {
                    Optional<TaskDispatcher.DispatchReservation> optionalDispatchReservation = taskDispatcher.tryReserve();

                    if (optionalDispatchReservation.isPresent()) {
                        TaskDispatcher.DispatchReservation reservation = optionalDispatchReservation.get();

                        TaskRunSnapshot taskRun = optionalReadyTask.get();

                        String workerId = UUID.randomUUID().toString();

                        try {
                            Optional<TaskAttemptSnapshotResult> optionalClaimTaskResult = stateManager.tryClaimTask(new TaskClaimRequest(workflowRunId, taskRun.getTaskId(), currentTime, workerId, attemptLeasePolicy.getInitialExpirationTime(currentTime), taskRun.getVersion()));

                            if (optionalClaimTaskResult.isPresent()) {
                                TaskAttemptSnapshotResult claimTaskResult = optionalClaimTaskResult.get();

                                TaskRunSnapshot claimedTaskRun = claimTaskResult.getTaskRunSnapshot();
                                TaskAttemptSnapshot claimedTaskAttempt = claimTaskResult.getTaskAttemptSnapshot();

                                workflowWakeUpService.requestScheduledAdvance(workflowRunId, claimedTaskAttempt.getLeaseExpirationTime());

                                CompiledTask compiledTask = compiledWorkflow.getCompiledTasks().get(claimedTaskRun.getTaskId());

                                try {
                                    reservation.dispatch(compiledTask, claimTaskResult);
                                } catch (RejectedExecutionException exception) {
                                    stateManager.tryReleaseUndispatchedAttempt(claimedTaskAttempt.getAttemptId(), claimedTaskAttempt.getWorkerId(), currentTime, claimedTaskAttempt.getVersion(), claimedTaskRun.getVersion());

                                    continue;
                                }

                                continue;
                            } else {
                                continue;
                            }
                        } finally {
                            reservation.close();
                        }
                    }
                }
            }

            consecutiveStartFailures = 0;

            Optional<TaskRunSnapshot> optionalCompletedTaskRun = stateManager.findNextPendingSuccessorProcessing(workflowRunId);

            if (optionalCompletedTaskRun.isPresent()) {
                TaskRunSnapshot completedTaskRun = optionalCompletedTaskRun.get();

                String completedTaskId = completedTaskRun.getTaskId();

                Optional<TaskRunSnapshot> optionalSuccessorProcessingClaimTaskRun = stateManager.tryClaimSuccessorProcessing(workflowRunId, completedTaskId, schedulerId, currentTime, successorProcessingLeasePolicy.getInitialExpirationTime(currentTime), completedTaskRun.getVersion());

                if (optionalSuccessorProcessingClaimTaskRun.isEmpty()) {
                    continue;
                }

                TaskRunSnapshot successorProcessingClaimTaskRun = optionalSuccessorProcessingClaimTaskRun.get();

                TransitionsAttemptResult taskCompletionProcessResult = processTaskCompletion(workflowRunId, completedTaskId, compiledWorkflow, currentTime);

                if (taskCompletionProcessResult.getConflicts() == 0) {
                    Optional<TaskRunSnapshot> successorProcessingCompletionResult = stateManager.tryCompleteSuccessorProcessing(workflowRunId, completedTaskId, successorProcessingClaimTaskRun.getVersion());

                    if (successorProcessingCompletionResult.isPresent()) {
                        continue;
                    } else {
                        continue;
                    }
                } else {
                    Optional<TaskRunSnapshot> successorProcessingReleaseResult = stateManager.tryReleaseSuccessorProcessing(workflowRunId, completedTaskId, schedulerId, successorProcessingClaimTaskRun.getVersion());

                    if (successorProcessingReleaseResult.isPresent()) {
                        continue;
                    } else {
                        continue;
                    }
                }
            }

            WorkflowCompletionResult workflowCompletionResult = stateManager.tryCompleteWorkflowRun(workflowRunId, currentTime, workflowRun.getVersion());

            WorkflowCompletionStatus workflowCompletionStatus = workflowCompletionResult.getWorkflowCompletionStatus();

            switch (workflowCompletionStatus) {
                case COMPLETED, NOT_READY:
                    return workflowCompletionResult.getWorkflowRunSnapshot();
                case CONFLICT:
                    continue;
                default:
                    throw new IllegalStateException("Unrecognized workflow completion status: " + workflowCompletionStatus);
            }
        }
    }

    private TransitionsAttemptResult initializeRootTasks(String workflowRunId, CompiledWorkflow compiledWorkflow, Instant currentTime) {
        int transitions = 0;
        int conflicts = 0;

        for (String rootTaskId : compiledWorkflow.getRootTaskIds()) {
            TaskRunSnapshot taskRun = stateManager.getTaskRun(workflowRunId, rootTaskId);

            if (taskRun.getTaskRunStatus() != TaskRunStatus.PENDING) {
                continue;
            }

            CompiledTask compiledTask = compiledWorkflow.getCompiledTasks().get(rootTaskId);

            if (compiledTask == null) {
                throw new IllegalStateException("Compiled task '" + rootTaskId + "' does not exist");
            }

            Optional<TaskRunSnapshot> optionalTaskRunSnapshot = evaluateConditionAndTryMarkTask(workflowRunId, rootTaskId, compiledTask.getCompiledTaskCondition(), currentTime, taskRun.getVersion());

            if (optionalTaskRunSnapshot.isPresent()) {
                transitions++;
            } else {
                conflicts++;
            }
        }

        return new TransitionsAttemptResult(transitions, conflicts);
    }

    private TransitionsAttemptResult processTaskCompletion(String workflowRunId, String completedTaskId, CompiledWorkflow compiledWorkflow, Instant currentTime) {
        Set<String> completedTaskSuccessors = compiledWorkflow.getSuccessors().getOrDefault(completedTaskId, Set.of());

        Map<String, TaskRunSnapshot> taskRuns = stateManager.getTaskRuns(workflowRunId);

        Map<String, CompiledTask> compiledTasks = compiledWorkflow.getCompiledTasks();

        int transitions = 0;
        int conflicts = 0;

        for (String taskId : completedTaskSuccessors) {
            TaskRunSnapshot successorTaskRun = taskRuns.get(taskId);

            if (successorTaskRun == null) {
                throw new IllegalStateException("Task '" + completedTaskId + "' has successor task '" + taskId + "' with missing task run snapshot");
            }

            if (successorTaskRun.getTaskRunStatus() != TaskRunStatus.PENDING) {
                continue;
            }

            DependencyEvaluation evaluation = evaluateDependencies(taskId, compiledWorkflow, taskRuns);

            DependencyDecision decision = evaluation.getDependencyDecision();

            CompiledTask compiledTask = compiledTasks.get(taskId);

            if (compiledTask == null) {
                throw new IllegalStateException("Compiled task '" + taskId + "' does not exist");
            }

            CompiledTaskCondition compiledTaskCondition = compiledTask.getCompiledTaskCondition();

            Optional<TaskRunSnapshot> optionalTaskRun;

            switch (decision) {
                case READY:
                    optionalTaskRun = evaluateConditionAndTryMarkTask(workflowRunId, taskId, compiledTaskCondition, currentTime, successorTaskRun.getVersion());

                    if (optionalTaskRun.isPresent()) {
                        transitions++;
                    } else {
                        conflicts++;
                    }

                    break;
                case SKIP:
                    TaskSkipType taskSkipType;

                    if (!(evaluation.getFailedPredecessors().isEmpty()) || !(evaluation.getFailureSkippedPredecessors().isEmpty())) {
                        taskSkipType = TaskSkipType.FAILURE;
                    } else {
                        taskSkipType = TaskSkipType.CONDITION;
                    }

                    if (taskSkipType == TaskSkipType.FAILURE) {
                        if (compiledTask.allowsSkippedPredecessors()) {
                            optionalTaskRun = stateManager.tryMarkTaskSkipped(workflowRunId, taskId, taskSkipType, "Skipped because predecessor tasks were unsuccessful: " + evaluation.getFailedPredecessors() + evaluation.getFailureSkippedPredecessors() + evaluation.getConditionSkippedPredecessors(), currentTime, successorTaskRun.getVersion());
                        } else {
                            optionalTaskRun = stateManager.tryMarkTaskSkipped(workflowRunId, taskId, taskSkipType, "Skipped because predecessor tasks were unsuccessful: " + evaluation.getFailedPredecessors() + evaluation.getFailureSkippedPredecessors(), currentTime, successorTaskRun.getVersion());
                        }
                    } else if (taskSkipType == TaskSkipType.CONDITION){
                        optionalTaskRun = stateManager.tryMarkTaskSkipped(workflowRunId, taskId, taskSkipType, "Skipped because predecessor tasks were unsuccessful: " + evaluation.getConditionSkippedPredecessors(), currentTime, successorTaskRun.getVersion());
                    } else {
                        throw new IllegalStateException("Unrecognized task skip type: " + taskSkipType);
                    }

                    if (optionalTaskRun.isPresent()) {
                        transitions++;
                    } else {
                        conflicts++;
                    }

                    break;
                case WAIT:
                    continue;
                default:
                    throw new IllegalStateException("Unrecognized dependency decision for task '" + taskId + "': " + decision);
            }
        }

        return new TransitionsAttemptResult(transitions, conflicts);
    }

    private DependencyEvaluation evaluateDependencies(String taskId, CompiledWorkflow compiledWorkflow, Map<String, TaskRunSnapshot> taskRuns) {
        Set<String> predecessors = compiledWorkflow.getPredecessors().get(taskId);

        if (predecessors == null) {
            throw new IllegalStateException("Task '" + taskId + "' does not have a predecessors set");
        }

        Set<String> unfinishedPredecessors = new LinkedHashSet<>();
        Set<String> conditionSkippedPredecessors = new LinkedHashSet<>();
        Set<String> failureSkippedPredecessors = new LinkedHashSet<>();
        Set<String> failedPredecessors = new LinkedHashSet<>();
        Set<String> successfulPredecessors = new LinkedHashSet<>();

        for (String predecessorTaskId : predecessors) {
            TaskRunSnapshot predecessorTaskRun = taskRuns.get(predecessorTaskId);

            if (predecessorTaskRun == null) {
                throw new IllegalStateException("Task '" + taskId + "' has predecessor task '" + predecessorTaskId + "' with missing task run snapshot");
            }

            TaskRunStatus predecessorTaskRunStatus = predecessorTaskRun.getTaskRunStatus();

            switch (predecessorTaskRunStatus) {
                case PENDING, READY, RUNNING, RETRY_WAIT:
                    unfinishedPredecessors.add(predecessorTaskId);
                    break;
                case FAILED, CANCELLED, REQUIRES_ATTENTION:
                    failedPredecessors.add(predecessorTaskId);
                    break;
                case SKIPPED:
                    if (predecessorTaskRun.getTaskSkipType() == TaskSkipType.CONDITION) {
                        conditionSkippedPredecessors.add(predecessorTaskId);
                    } else if (predecessorTaskRun.getTaskSkipType() == TaskSkipType.FAILURE) {
                        failureSkippedPredecessors.add(predecessorTaskId);
                    }

                    break;
                case SUCCEEDED:
                    successfulPredecessors.add(predecessorTaskId);
                    break;
                default:
                    throw new IllegalStateException("Task '" + predecessorTaskId + "' has unrecognized task run status: " + predecessorTaskRunStatus);
            }
        }

        CompiledTask compiledTask = compiledWorkflow.getCompiledTasks().get(taskId);

        if (compiledTask == null) {
            throw new IllegalStateException("Compiled task '" + taskId + "' does not exist");
        }

        boolean allowSkippedPredecessors = compiledTask.allowsSkippedPredecessors();

        if (!(failedPredecessors.isEmpty()) || !(failureSkippedPredecessors.isEmpty())) {
            return new DependencyEvaluation(DependencyDecision.SKIP, unfinishedPredecessors, conditionSkippedPredecessors, failureSkippedPredecessors, failedPredecessors, successfulPredecessors);
        } else if (!(unfinishedPredecessors.isEmpty())) {
            return new DependencyEvaluation(DependencyDecision.WAIT, unfinishedPredecessors, conditionSkippedPredecessors, failureSkippedPredecessors, failedPredecessors, successfulPredecessors);
        } else if (!(conditionSkippedPredecessors.isEmpty())) {
            if (!(allowSkippedPredecessors)) {
                return new DependencyEvaluation(DependencyDecision.SKIP, unfinishedPredecessors, conditionSkippedPredecessors, failureSkippedPredecessors, failedPredecessors, successfulPredecessors);
            } else if (!(successfulPredecessors.isEmpty())) {
                return new DependencyEvaluation(DependencyDecision.READY, unfinishedPredecessors, conditionSkippedPredecessors, failureSkippedPredecessors, failedPredecessors, successfulPredecessors);
            } else {
                return new DependencyEvaluation(DependencyDecision.SKIP, unfinishedPredecessors, conditionSkippedPredecessors, failureSkippedPredecessors, failedPredecessors, successfulPredecessors);
            }
        } else {
            return new DependencyEvaluation(DependencyDecision.READY, unfinishedPredecessors, conditionSkippedPredecessors, failureSkippedPredecessors, failedPredecessors, successfulPredecessors);
        }
    }

    private Optional<TaskRunSnapshot> evaluateConditionAndTryMarkTask(String workflowRunId, String taskId, CompiledTaskCondition compiledTaskCondition, Instant currentTime, long expectedVersion) {
        boolean conditionEvaluation;

        if (compiledTaskCondition == null) {
            conditionEvaluation = true;
        } else {
            Object leftValue = taskInputResolver.resolve(compiledTaskCondition.getLeftCompiledValue(), workflowRunId);
            Object rightValue = taskInputResolver.resolve(compiledTaskCondition.getRightCompiledValue(), workflowRunId);

            ConditionOperator conditionOperator = compiledTaskCondition.getConditionOperator();

            conditionEvaluation = conditionEvaluator.evaluate(leftValue, conditionOperator, rightValue);
        }

        Optional<TaskRunSnapshot> optionalTaskRun;

        if (conditionEvaluation) {
            optionalTaskRun = stateManager.tryMarkTaskReady(workflowRunId, taskId, currentTime, expectedVersion);
        } else {
            optionalTaskRun = stateManager.tryMarkTaskSkipped(workflowRunId, taskId, TaskSkipType.CONDITION, "Skipped because condition was false", currentTime, expectedVersion);
        }

        return optionalTaskRun;
    }
}