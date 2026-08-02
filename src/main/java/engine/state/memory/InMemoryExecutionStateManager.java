package engine.state.memory;

import java.util.*;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

import engine.compilation.CompiledWorkflow;
import engine.execution.TaskFailure;
import engine.state.*;
import engine.values.ImmutableValues;

public class InMemoryExecutionStateManager implements ExecutionStateManager {
    private final ReentrantLock lock = new ReentrantLock();
    private final Clock clock;
    private final Map<String, StoredCompiledWorkflow> compiledWorkflows = new LinkedHashMap<>();
    private final Map<String, MutableWorkflowRun> workflowRuns = new LinkedHashMap<>();
    private final Map<TaskRunKey, MutableTaskRun> taskRuns = new LinkedHashMap<>();
    private final Map<String, MutableTaskAttempt> taskAttempts = new LinkedHashMap<>();
    private final Map<String, LinkedHashSet<String>> compiledWorkflowIdsByWorkflowId = new LinkedHashMap<>();
    private final Map<WorkflowHashKey, String> compiledWorkflowIdByHash = new LinkedHashMap<>();
    private final Map<String, LinkedHashSet<String>> taskIdsByWorkflowRunId = new LinkedHashMap<>();
    private final Map<TaskRunKey, List<String>> attemptIdsByTaskRunKey = new LinkedHashMap<>();

    public InMemoryExecutionStateManager(Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        this.clock = clock;
    }

    @Override
    public CompiledWorkflowSnapshot storeCompiledWorkflow(String workflowId, CompiledWorkflow compiledWorkflow) {
        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (compiledWorkflow == null) {
            throw new IllegalArgumentException("Compiled workflow cannot be null");
        }

        String compiledWorkflowHash = compiledWorkflowHasher.hash(compiledWorkflow);

        WorkflowHashKey workflowHashKey = new WorkflowHashKey(workflowId, compiledWorkflowHash);

        String compiledWorkflowId;

        lock.lock();

        try {
            String existingCompiledWorkflowId = compiledWorkflowIdByHash.get(workflowHashKey);

            if (existingCompiledWorkflowId != null) {
                StoredCompiledWorkflow existingCompiledWorkflow = compiledWorkflows.get(existingCompiledWorkflowId);

                if (existingCompiledWorkflow == null) {
                    throw new IllegalStateException("Compiled workflow hash index points to id with missing compiled workflow: " + existingCompiledWorkflowId);
                }

                return existingCompiledWorkflow.getSnapshot();
            }

            do {
                compiledWorkflowId = UUID.randomUUID().toString();
            } while (compiledWorkflows.containsKey(compiledWorkflowId));

            StoredCompiledWorkflow storedCompiledWorkflow = new StoredCompiledWorkflow(
                    compiledWorkflowId,
                    workflowId,
                    compiledWorkflowHash,
                    compiledWorkflow,
                    clock.instant()
            );

            compiledWorkflows.put(compiledWorkflowId, storedCompiledWorkflow);

            LinkedHashSet<String> compiledWorkflowIds = compiledWorkflowIdsByWorkflowId.get(workflowId);

            if (compiledWorkflowIds == null) {
                compiledWorkflowIds = new LinkedHashSet<>();

                compiledWorkflowIdsByWorkflowId.put(workflowId, compiledWorkflowIds);
            }

            compiledWorkflowIds.add(compiledWorkflowId);

            return storedCompiledWorkflow.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public CompiledWorkflowSnapshot getCompiledWorkflow(String compiledWorkflowId) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        lock.lock();

        try {
            StoredCompiledWorkflow storedCompiledWorkflow = compiledWorkflows.get(compiledWorkflowId);

            if (storedCompiledWorkflow == null) {
                return null;
            }

            return storedCompiledWorkflow.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public WorkflowRunSnapshot createWorkflowRun(String workflowRunId, String compiledWorkflowId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalStateException("Workflow run id cannot be null or blank");
        }

        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        lock.lock();

        try {
            if (workflowRuns.containsKey(workflowRunId)) {
                throw new IllegalStateException("Workflow run already exists: " + workflowRunId);
            }

            StoredCompiledWorkflow storedCompiledWorkflow = compiledWorkflows.get(compiledWorkflowId);

            if (storedCompiledWorkflow == null) {
                throw new IllegalStateException("Stored compiled workflow does not exist: " + compiledWorkflowId);
            }

            // I let the creation time be the same for the workflow and for all the tasks
            // This is technically incorrect but I think avoids problems about different workflows' task creation times being staggered around each other
            Instant creationTime = clock.instant();

            MutableWorkflowRun workflowRun = new MutableWorkflowRun(workflowRunId, compiledWorkflowId, creationTime);

            workflowRuns.put(workflowRunId, workflowRun);

            LinkedHashSet<String> taskIds = new LinkedHashSet<>();

            for (String taskId : storedCompiledWorkflow.getCompiledWorkflow().getCompiledTasks().keySet()) {
                TaskRunKey taskRunKey = new TaskRunKey(workflowRunId, taskId);
                String idempotencyKey = workflowRunId + ":" + taskId;

                taskRuns.put(taskRunKey, new MutableTaskRun(workflowRunId, taskId, idempotencyKey, creationTime));

                taskIds.add(taskId);

                attemptIdsByTaskRunKey.put(taskRunKey, new ArrayList<>());
            }

            taskIdsByWorkflowRunId.put(workflowRunId, taskIds);

            return workflowRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public WorkflowRunSnapshot getWorkflowRun(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                return null;
            }

            return workflowRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<WorkflowRunSnapshot> tryStartWorkflowRun(String workflowRunId, Instant startTime, long expectedVersion) {
        if (workflowRunId == null) {
            throw new IllegalArgumentException("Workflow run id cannot be null");
        }

        if (startTime == null) {
            throw new IllegalArgumentException("Workflow run start time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();

            if (workflowRunStatus != WorkflowRunStatus.CREATED) {
                return Optional.empty();
            }

            if (workflowRun.getVersion() != expectedVersion){
                return Optional.empty();
            }

            workflowRun.setWorkflowRunStatus(WorkflowRunStatus.RUNNING);
            workflowRun.setStartTime(startTime);
            workflowRun.incrementVersion();

            return Optional.of(workflowRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public TaskRunSnapshot getTaskRun(String workflowRunId, String taskId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                return null;
            }

            return taskRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Map<String, TaskRunSnapshot> getTaskRuns(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        lock.lock();

        try {
            if (workflowRuns.get(workflowRunId) == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            Set<String> taskIds = taskIdsByWorkflowRunId.get(workflowRunId);

            if (taskIds == null) {
                throw new IllegalStateException("Workflow run has no task id set associated with it: " + workflowRunId);
            }

            Map<String, TaskRunSnapshot> workflowRunTaskRuns = new LinkedHashMap<>();

            for (String taskId : taskIds) {
                MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                workflowRunTaskRuns.put(taskId, taskRun.getSnapshot());
            }

            return Collections.unmodifiableMap(new LinkedHashMap<>(workflowRunTaskRuns));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkTaskReady(String workflowRunId, String taskId, Instant readyTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (readyTime == null) {
            throw new IllegalArgumentException("Task ready time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            if (workflowRun.getWorkflowRunStatus() != WorkflowRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark task ready because workflow run is not running: " + workflowRunId);
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.PENDING) {
                return Optional.empty();
            }

            if (taskRun.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            taskRun.setTaskRunStatus(TaskRunStatus.READY);
            taskRun.setReadyTime(readyTime);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryPromoteRetry(String workflowRunId, String taskId, Instant readyTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (readyTime == null) {
            throw new IllegalArgumentException("Ready time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            if (taskRun.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            if (taskRun.getTaskRunStatus() != TaskRunStatus.RETRY_WAIT) {
                return Optional.empty();
            }

            Instant nextAttemptTime = taskRun.getNextAttemptTime();

            if (nextAttemptTime == null) {
                throw new IllegalStateException("Task in RETRY_WAIT has no next attempt time: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            if (readyTime.isBefore(nextAttemptTime)) {
                return Optional.empty();
            }

            taskRun.setTaskRunStatus(TaskRunStatus.READY);
            taskRun.setReadyTime(readyTime);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }


    @Override
    public Optional<TaskAttemptSnapshotResult> tryClaimTask(TaskClaimRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Attempt start request cannot be null");
        }

        lock.lock();

        try {
            String workflowRunId = request.getWorkflowRunId();

            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            if (workflowRun.getWorkflowRunStatus() != WorkflowRunStatus.RUNNING) {
                throw new IllegalStateException("Workflow run is not running: " + workflowRunId);
            }

            String taskId = request.getTaskId();

            TaskRunKey taskRunKey = new TaskRunKey(workflowRunId, taskId);

            MutableTaskRun taskRun = taskRuns.get(taskRunKey);

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.READY) {
                return Optional.empty();
            }

            if (taskRun.getVersion() != request.getExpectedVersion()) {
                return Optional.empty();
            }

            String attemptId = UUID.randomUUID().toString();

            if (taskAttempts.containsKey(attemptId)) {
                throw new IllegalStateException("Generated duplicate UUID attempt id: " + attemptId);
            }

            int attemptNumber = taskRun.getAttemptCount() + 1;
            Instant startTime = request.getStartTime();

            MutableTaskAttempt taskAttempt = new MutableTaskAttempt(
                    attemptId,
                    workflowRunId,
                    taskId,
                    attemptNumber,
                    startTime,
                    request.getWorkerId(),
                    request.getLeaseExpirationTime()
            );

            taskAttempts.put(attemptId, taskAttempt);

            List<String> attemptIds = attemptIdsByTaskRunKey.get(taskRunKey);

            if (attemptIds == null) {
                throw new IllegalStateException("Task run has no attempt id set associated with it: workflowRunId=" + workflowRunId + "; taskId:" + taskRunKey);
            }

            attemptIds.add(attemptId);

            taskRun.setTaskRunStatus(TaskRunStatus.RUNNING);

            taskRun.setAttemptCount(attemptNumber);

            if (taskRun.getStartTime() == null) {
                taskRun.setStartTime(startTime);
            }

            taskRun.setReadyTime(null);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return Optional.of(new TaskAttemptSnapshotResult(taskRun.getSnapshot(), taskAttempt.getSnapshot()));
        } finally {
            lock.unlock();
        }
    }

    public Optional<TaskAttemptSnapshotResult> tryRecordResolvedInput(String workflowRunId, String taskId, String attemptId, Map<String, Object> resolvedInput, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (resolvedInput == null) {
            throw new IllegalArgumentException("Resolved input cannot be null");
        }

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
        }

        lock.lock();
        try {
            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
            }

            if (taskRun.getVersion() != expectedTaskRunVersion) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (taskRun.getTaskRunStatus() != TaskRunStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            Map<String, Object> attemptResolvedInput = ImmutableValues.deepImmutableCopyMap(resolvedInput);
            Map<String, Object> taskRunResolvedInput = taskRun.getResolvedInput();

            if (taskRunResolvedInput == null) {
                taskRun.setResolvedInput(attemptResolvedInput);
            } else if (!(taskRunResolvedInput.equals(attemptResolvedInput))) {
                throw new IllegalStateException("Retry input differs from the original resolved input");
            }

            return Optional.of(new TaskAttemptSnapshotResult(taskRun.getSnapshot(), taskAttempt.getSnapshot()));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public TaskAttemptSnapshot getAttempt(String attemptId) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
            }

            return taskAttempt.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public List<TaskAttemptSnapshot> getTaskAttempts(String workflowRunId, String taskId) {
        lock.lock();

        try {
            TaskRunKey taskRunKey = new TaskRunKey(workflowRunId, taskId);

            MutableTaskRun taskRun = taskRuns.get(taskRunKey);

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            List<String> attemptIds = attemptIdsByTaskRunKey.get(taskRunKey);

            if (attemptIds == null) {
                throw new IllegalStateException("Task run has no attempt id set associated with it: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            List<TaskAttemptSnapshot> taskRunAttempts = new ArrayList<>(attemptIds.size());

            for (String attemptId : attemptIds) {
                MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

                if (taskAttempt == null) {
                    throw new IllegalStateException("Mutable task attempt cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                taskRunAttempts.add(taskAttempt.getSnapshot());
            }

            return List.copyOf(taskRunAttempts);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public TaskRunSnapshot markAttemptSucceeded(String attemptId, Map<String, Object> output, Instant completionTime) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (output == null) {
            throw new IllegalArgumentException("Output cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Task attempt cannot be null");
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            TaskAttemptStatus taskAttemptStatus = taskAttempt.getTaskAttemptStatus();

            if (taskAttemptStatus != TaskAttemptStatus.RUNNING) {
                throw new IllegalStateException("Cannot change attempt '" + attemptId + "' of task '" + taskId + "' in workflow run '" + workflowRunId + "' from " + taskAttemptStatus + " to SUCCEEDED");
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' SUCCEEDED because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            Map<String, Object> immutableOutput = ImmutableValues.deepImmutableCopyMap(output);

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.SUCCEEDED);
            taskAttempt.setOutput(immutableOutput);
            taskAttempt.setTaskFailure(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.SUCCEEDED);

            taskRun.setOutput(immutableOutput);
            taskRun.setLastFailure(null);
            taskRun.setNextAttemptTime(null);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementVersion();

            return taskRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public TaskRunSnapshot markAttemptWaitingForRetry(String attemptId, TaskFailure taskFailure, Instant completionTime, Instant nextAttemptTime) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (taskFailure == null) {
            throw new IllegalArgumentException("Task failure cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (nextAttemptTime == null) {
            throw new IllegalArgumentException("Next attempt time cannot be null");
        }

        if (nextAttemptTime.isBefore(completionTime)) {
            throw new IllegalArgumentException("Next attempt time cannot be before the current attempt's completion time");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null");
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            TaskAttemptStatus taskAttemptStatus = taskAttempt.getTaskAttemptStatus();

            if (!(taskAttemptStatus == TaskAttemptStatus.RUNNING)) {
                throw new IllegalStateException("Cannot change attempt '" + attemptId + "' of task '" + taskId + "' in workflow run '" + workflowRunId + "' from " + taskAttemptStatus + " to RETRY_WAIT");
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' RETRY_WAIT because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.FAILED);

            taskAttempt.setTaskFailure(taskFailure);
            taskAttempt.setOutput(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.RETRY_WAIT);

            taskRun.setLastFailure(taskFailure);
            taskRun.setNextAttemptTime(nextAttemptTime);
            taskRun.setOutput(null);
            taskRun.incrementVersion();

            return taskRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public TaskRunSnapshot markAttemptPermanentlyFailed(String attemptId, TaskFailure taskFailure, Instant completionTime) {
        return completeAttemptFailure(attemptId, taskFailure, completionTime, TaskRunStatus.FAILED);
    }

    @Override
    public TaskRunSnapshot markAttemptRequiresAttention(String attemptId, TaskFailure taskFailure, Instant completionTime) {
        return completeAttemptFailure(attemptId, taskFailure, completionTime, TaskRunStatus.REQUIRES_ATTENTION);
    }

    @Override
    public TaskRunSnapshot markTaskFailedBeforeAttempt(String workflowRunId, String taskId, TaskFailure taskFailure, Instant completionTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (taskFailure == null) {
            throw new IllegalArgumentException("Task failure cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        lock.lock();

        try {
            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.READY) {
                throw new IllegalStateException("Cannot change task '" + taskId + "' in workflow run " + workflowRunId + " from " + taskRunStatus + " to before-attempt FAILED");
            }

            taskRun.setTaskRunStatus(TaskRunStatus.FAILED);

            taskRun.setLastFailure(taskFailure);
            taskRun.setCompletionTime(completionTime);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return taskRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkTaskSkipped(String workflowRunId, String taskId, String skipReason, Instant completionTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (skipReason == null || skipReason.isBlank()) {
            throw new IllegalArgumentException("Skip reason cannot be null or blank");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.PENDING) {
                return Optional.empty();
            }

            if (taskRun.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            taskRun.setTaskRunStatus(TaskRunStatus.SKIPPED);

            taskRun.setSkipReason(skipReason);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public WorkflowRunSnapshot cancelWorkflow(String workflowRunId, String cancellationReason, Instant completionTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (cancellationReason == null || cancellationReason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason cannot be null or blank");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null or blank");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();

            if (workflowRunStatus.isTerminal()) {
                throw new IllegalStateException("Cannot change workflow run '" + workflowRunId + "' from " + workflowRunStatus + " to CANCELLED");
            }

            Set<String> taskIds = taskIdsByWorkflowRunId.get(workflowRunId);

            for (String taskId : taskIds) {
                MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

                if (taskRunStatus.isTerminal()) {
                    continue;
                }

                taskRun.setTaskRunStatus(TaskRunStatus.CANCELLED);

                taskRun.setCancellationReason(cancellationReason);
                taskRun.setCompletionTime(completionTime);
                taskRun.setNextAttemptTime(null);
                taskRun.incrementVersion();
            }

            workflowRun.setWorkflowRunStatus(WorkflowRunStatus.CANCELLED);

            workflowRun.setCancellationReason(cancellationReason);
            workflowRun.setCompletionTime(completionTime);
            workflowRun.incrementVersion();

            return workflowRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }

    private TaskRunSnapshot completeAttemptFailure(String attemptId, TaskFailure taskFailure, Instant completionTime, TaskRunStatus terminalTaskStatus) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (taskFailure == null) {
            throw new IllegalArgumentException("Task failure cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (terminalTaskStatus != TaskRunStatus.FAILED && terminalTaskStatus != TaskRunStatus.REQUIRES_ATTENTION) {
            throw new IllegalArgumentException("Invalid terminal failure status: " + terminalTaskStatus);
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null");
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            TaskAttemptStatus taskAttemptStatus = taskAttempt.getTaskAttemptStatus();

            if (taskAttemptStatus != TaskAttemptStatus.RUNNING) {
                throw new IllegalStateException("Cannot change attempt '" + attemptId + "' of task '" + taskId + "' in workflow run '" + workflowRunId + "' from " + taskAttemptStatus + " to " + terminalTaskStatus);
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' " + terminalTaskStatus + " because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.FAILED);

            taskAttempt.setTaskFailure(taskFailure);
            taskAttempt.setOutput(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(terminalTaskStatus);
            taskRun.setLastFailure(taskFailure);
            taskRun.setOutput(null);
            taskRun.setNextAttemptTime(null);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementVersion();

            return taskRun.getSnapshot();
        } finally {
            lock.unlock();
        }
    }
}