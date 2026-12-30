package workflow.engine.state.memory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.*;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.execution.TaskFailure;
import workflow.engine.execution.TaskSkipType;
import workflow.engine.execution.WorkflowCompletionResult;
import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.state.*;
import workflow.engine.state.database.ExecutionStateStorageException;
import workflow.engine.values.ImmutableValues;

public class InMemoryExecutionStateManager implements ExecutionStateManager {
    private final ReentrantLock lock = new ReentrantLock();
    private final Clock clock;
    private final CompiledWorkflowHasher compiledWorkflowHasher;
    private final Map<String, StoredCompiledWorkflow> compiledWorkflows = new LinkedHashMap<>();
    private final Map<String, MutableWorkflowRun> workflowRuns = new LinkedHashMap<>();
    private final Map<TaskRunKey, MutableTaskRun> taskRuns = new LinkedHashMap<>();
    private final Map<String, MutableTaskAttempt> taskAttempts = new LinkedHashMap<>();
    private final Map<String, LinkedHashSet<String>> compiledWorkflowIdsByWorkflowId = new LinkedHashMap<>();
    private final Map<WorkflowHashKey, String> compiledWorkflowIdByHash = new LinkedHashMap<>();
    private final Map<String, LinkedHashSet<String>> taskIdsByWorkflowRunId = new LinkedHashMap<>();
    private final Map<TaskRunKey, List<String>> attemptIdsByTaskRunKey = new LinkedHashMap<>();
    private final Map<String, LinkedHashSet<String>> readyTaskIdsByWorkflowRunId = new LinkedHashMap<>();
    private final Map<String, PriorityQueue<RetryWaitEntry>> retryWaitEntriesByWorkflowRunId = new LinkedHashMap<>();
    private final Map<String, LinkedHashSet<String>> taskIdsPendingSuccessorProcessingByWorkflowRunId = new LinkedHashMap<>();
    private final Map<String, PriorityQueue<AttemptLeaseExpirationEntry>> attemptLeaseExpirationEntriesByWorkflowRunId = new LinkedHashMap<>();
    private final Map<String, PriorityQueue<SuccessorProcessingLeaseExpirationEntry>> successorProcessingLeaseExpirationEntriesByWorkflowRunId = new LinkedHashMap<>();
    private final Map<String, PriorityQueue<SchedulerLeaseExpirationEntry>> schedulerLeaseExpirationEntriesByWorkflowRunId = new LinkedHashMap<>();

    public InMemoryExecutionStateManager(Clock clock, CompiledWorkflowHasher compiledWorkflowHasher) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        if (compiledWorkflowHasher == null) {
            throw new IllegalArgumentException("Compiled workflow hasher cannot be null");
        }

        this.clock = clock;
        this.compiledWorkflowHasher = compiledWorkflowHasher;
    }

    @Override
    public CompiledWorkflowSnapshot storeCompiledWorkflow(String workflowId, String workflowName, CompiledWorkflow compiledWorkflow) {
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
                    workflowName,
                    compiledWorkflowHash,
                    compiledWorkflow,
                    clock.instant()
            );

            compiledWorkflows.put(compiledWorkflowId, storedCompiledWorkflow);
            compiledWorkflowIdByHash.put(workflowHashKey, compiledWorkflowId);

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
    public Map<String, CompiledWorkflowSnapshot> getCompiledWorkflows() {
        lock.lock();

        try {
            Map<String, CompiledWorkflowSnapshot> compiledWorkflowSnapshots = new LinkedHashMap<>();

            for (Map.Entry<String, StoredCompiledWorkflow> entry : compiledWorkflows.entrySet()) {
                compiledWorkflowSnapshots.put(entry.getKey(), entry.getValue().getSnapshot());
            }

            return compiledWorkflowSnapshots;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Map<String, CompiledWorkflowSnapshot> getCompiledWorkflowsByWorkflowIds(Set<String> workflowIds) {
        if (workflowIds == null) {
            throw new IllegalArgumentException("Workflow ids set cannot be null");
        }

        lock.lock();

        try {
            Map<String, CompiledWorkflowSnapshot> compiledWorkflowSnapshots = new LinkedHashMap<>();

            for (String workflowId : workflowIds) {
                Set<String> workflowCompiledWorkflowIds = compiledWorkflowIdsByWorkflowId.get(workflowId);

                for (String compiledWorkflowId : workflowCompiledWorkflowIds) {
                    CompiledWorkflowSnapshot compiledWorkflowSnapshot = compiledWorkflows.get(compiledWorkflowId).getSnapshot();
                    compiledWorkflowSnapshots.put(compiledWorkflowId, compiledWorkflowSnapshot);
                }
            }

            return compiledWorkflowSnapshots;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public CompiledWorkflowSummary getCompiledWorkflowSummary(String compiledWorkflowId) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        lock.lock();

        try {
            StoredCompiledWorkflow storedCompiledWorkflow = compiledWorkflows.get(compiledWorkflowId);

            if (storedCompiledWorkflow == null) {
                return null;
            }

            return storedCompiledWorkflow.getSummary();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Map<String, CompiledWorkflowSummary> getCompiledWorkflowSummariesByWorkflowIds(Set<String> workflowIds) {
        if (workflowIds == null) {
            throw new IllegalArgumentException("Workflow ids set cannot be null");
        }

        lock.lock();

        try {
            Map<String, CompiledWorkflowSummary> compiledWorkflowSummaries = new LinkedHashMap<>();

            for (String workflowId : workflowIds) {
                Set<String> workflowCompiledWorkflowIds = compiledWorkflowIdsByWorkflowId.get(workflowId);

                for (String compiledWorkflowId : workflowCompiledWorkflowIds) {
                    CompiledWorkflowSummary compiledWorkflowSummary = compiledWorkflows.get(compiledWorkflowId).getSummary();
                    compiledWorkflowSummaries.put(compiledWorkflowId, compiledWorkflowSummary);
                }
            }

            return compiledWorkflowSummaries;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<WorkflowRunSnapshot> tryCreateWorkflowRun(String workflowRunId, String compiledWorkflowId, String schedulerId, Duration schedulerLeaseDuration) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalStateException("Workflow run id cannot be null or blank");
        }

        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        if (schedulerLeaseDuration == null) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be null");
        }

        lock.lock();

        try {
            if (workflowRuns.containsKey(workflowRunId)) {
                return Optional.empty();
            }

            StoredCompiledWorkflow storedCompiledWorkflow = compiledWorkflows.get(compiledWorkflowId);

            if (storedCompiledWorkflow == null) {
                throw new IllegalStateException("Stored compiled workflow does not exist: " + compiledWorkflowId);
            }

            // I let the creation time be the same for the workflow and for all the tasks
            // This is technically incorrect but I think avoids problems about different workflows' task creation times being staggered around each other
            Instant creationTime = clock.instant();

            MutableWorkflowRun workflowRun = new MutableWorkflowRun(workflowRunId, compiledWorkflowId, creationTime, schedulerId, creationTime.plus(schedulerLeaseDuration));

            workflowRuns.put(workflowRunId, workflowRun);

            String workflowId = storedCompiledWorkflow.getWorkflowId();

            LinkedHashSet<String> taskIds = new LinkedHashSet<>();

            for (String taskId : storedCompiledWorkflow.getCompiledWorkflow().getCompiledTasks().keySet()) {
                if (taskId == null) {
                    throw new IllegalStateException("Workflow '" + workflowId + "' cannot have a null task id");
                }

                TaskRunKey taskRunKey = new TaskRunKey(workflowRunId, taskId);
                String idempotencyKey = workflowRunId + ":" + taskId;

                taskRuns.put(taskRunKey, new MutableTaskRun(workflowRunId, taskId, idempotencyKey, creationTime));

                taskIds.add(taskId);

                attemptIdsByTaskRunKey.put(taskRunKey, new ArrayList<>());
            }

            taskIdsByWorkflowRunId.put(workflowRunId, taskIds);

            readyTaskIdsByWorkflowRunId.put(workflowRunId, new LinkedHashSet<>());

            retryWaitEntriesByWorkflowRunId.put(workflowRunId, new PriorityQueue<>());

            taskIdsPendingSuccessorProcessingByWorkflowRunId.put(workflowRunId, new LinkedHashSet<>());

            attemptLeaseExpirationEntriesByWorkflowRunId.put(workflowRunId, new PriorityQueue<>());
            successorProcessingLeaseExpirationEntriesByWorkflowRunId.put(workflowRunId, new PriorityQueue<>());

            return Optional.of(workflowRun.getSnapshot());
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
    public Map<String, WorkflowRunSnapshot> getWorkflowRuns() {
        lock.lock();

        try {
            Map<String, WorkflowRunSnapshot> workflowRunSnapshots = new LinkedHashMap<>();

            for (Map.Entry<String, MutableWorkflowRun> entry : workflowRuns.entrySet()) {
                workflowRunSnapshots.put(entry.getKey(), entry.getValue().getSnapshot());
            }

            return workflowRunSnapshots;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Map<String, WorkflowRunSnapshot> getWorkflowRunsByWorkflowIds(Set<String> workflowIds) {
        if (workflowIds == null) {
            throw new IllegalArgumentException("Workflow ids set cannot be null");
        }

        lock.lock();

        try {
            Map<String, WorkflowRunSnapshot> workflowRunSnapshots = new LinkedHashMap<>();

            for (Map.Entry<String, MutableWorkflowRun> entry : workflowRuns.entrySet()) {
                MutableWorkflowRun mutableWorkflowRun = entry.getValue();

                String compiledWorkflowId = mutableWorkflowRun.getCompiledWorkflowId();
                StoredCompiledWorkflow storedCompiledWorkflow = compiledWorkflows.get(compiledWorkflowId);
                String workflowId = storedCompiledWorkflow.getWorkflowId();

                if (workflowIds.contains(workflowId)) {
                    workflowRunSnapshots.put(entry.getKey(), mutableWorkflowRun.getSnapshot());
                }
            }

            return workflowRunSnapshots;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public List<String> getStartedWorkflowRunIds() {
        lock.lock();

        try {
            List<String> startedWorkflowRunIds = new ArrayList<>();

            for (Map.Entry<String, MutableWorkflowRun> entry : workflowRuns.entrySet()) {
                MutableWorkflowRun workflowRun = entry.getValue();

                WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();

                if (workflowRunStatus == WorkflowRunStatus.CREATED || workflowRunStatus == WorkflowRunStatus.RUNNING) {
                    startedWorkflowRunIds.add(entry.getKey());
                }
            }

            return startedWorkflowRunIds;
        } finally {
            lock.unlock();;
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

            LinkedHashSet<String> readyTaskIds = readyTaskIdsByWorkflowRunId.get(workflowRunId);

            if (readyTaskIds == null) {
                throw new IllegalStateException("Workflow run has no ready task id set associated with it: " + workflowRunId);
            }

            readyTaskIds.add(taskId);

            taskRun.setReadyTime(readyTime);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> findNextReadyTask(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            LinkedHashSet<String> readyTaskIds = readyTaskIdsByWorkflowRunId.get(workflowRunId);

            if (readyTaskIds == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            if (readyTaskIds.isEmpty()) {
                return Optional.empty();
            }

            String taskId = readyTaskIds.iterator().next();

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.READY) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus + " even though it is in the READY tasks index");
            }

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryPromoteNextEligibleRetry(String workflowRunId, Instant readyTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (readyTime == null) {
            throw new IllegalArgumentException("Ready time cannot be null");
        }

        lock.lock();

        try {
            PriorityQueue<RetryWaitEntry> retryWaitEntries = retryWaitEntriesByWorkflowRunId.get(workflowRunId);

            if (retryWaitEntries == null) {
                throw new IllegalStateException("Workflow run has no retry wait entry priority queue associated with it: " + workflowRunId);
            }

            if (retryWaitEntries.isEmpty()) {
                return Optional.empty();
            }

            while (!(retryWaitEntries.isEmpty())) {
                MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

                if (workflowRun == null) {
                    throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
                }

                RetryWaitEntry retryWaitEntry = retryWaitEntries.peek();

                String taskId = retryWaitEntry.getTaskId();

                MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                Instant nextAttemptTime = taskRun.getNextAttemptTime();

                if (nextAttemptTime == null) {
                    throw new IllegalStateException("Task in RETRY_WAIT has no next attempt time: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (
                        taskRun.getVersion() != retryWaitEntry.getVersion()
                        || taskRun.getTaskRunStatus() != TaskRunStatus.RETRY_WAIT
                        || !(taskRun.getNextAttemptTime().equals(retryWaitEntry.getNextAttemptTime()))
                ) {
                    retryWaitEntries.poll();

                    continue;
                }

                if (readyTime.isBefore(nextAttemptTime)) {
                    return Optional.empty();
                }

                RetryWaitEntry removedEntry = retryWaitEntries.poll();

                if (removedEntry != retryWaitEntry) {
                    throw new IllegalStateException("Retry wait entry priority queue head changed while state manager operations were locked");
                }

                LinkedHashSet<String> readyTaskIds = readyTaskIdsByWorkflowRunId.get(workflowRunId);

                if (readyTaskIds == null) {
                    throw new IllegalStateException("Workflow run has no ready task id set associated with it: " + workflowRunId);
                }

                readyTaskIds.add(taskId);

                taskRun.setTaskRunStatus(TaskRunStatus.READY);
                taskRun.setReadyTime(readyTime);
                taskRun.setNextAttemptTime(null);
                taskRun.incrementVersion();

                return Optional.of(taskRun.getSnapshot());
            }

            return Optional.empty();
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
            Instant leaseExpirationTime = request.getLeaseExpirationTime();

            MutableTaskAttempt taskAttempt = new MutableTaskAttempt(
                    attemptId,
                    workflowRunId,
                    taskId,
                    attemptNumber,
                    startTime,
                    request.getWorkerId(),
                    leaseExpirationTime
            );

            taskAttempts.put(attemptId, taskAttempt);

            List<String> attemptIds = attemptIdsByTaskRunKey.get(taskRunKey);

            if (attemptIds == null) {
                throw new IllegalStateException("Task run has no attempt id set associated with it: workflowRunId=" + workflowRunId + "; taskId:" + taskRunKey);
            }

            attemptIds.add(attemptId);

            PriorityQueue<AttemptLeaseExpirationEntry> attemptLeaseExpirationEntries = attemptLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            if (attemptLeaseExpirationEntries == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no attempt lease expiration priority queue associated with it");
            }

            attemptLeaseExpirationEntries.add(new AttemptLeaseExpirationEntry(leaseExpirationTime, attemptId, taskAttempt.getVersion()));

            taskRun.setTaskRunStatus(TaskRunStatus.RUNNING);

            Set<String> workflowReadyTaskIds = readyTaskIdsByWorkflowRunId.get(workflowRunId);

            if (workflowReadyTaskIds == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no ready task ids set associated with it");
            }

            workflowReadyTaskIds.remove(taskId);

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

    @Override
    public Optional<TaskAttemptSnapshot> tryRenewAttemptLease(String attemptId, String workerId, Duration leaseDuration, long expectedVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (leaseDuration == null) {
            throw new IllegalArgumentException("Lease duration cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
            }

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            if (!(taskAttempt.getWorkerId().equals(workerId))) {
                return Optional.empty();
            }

            if (!(taskAttempt.getLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            if (taskRun.getTaskRunStatus() != TaskRunStatus.RUNNING) {
                return Optional.empty();
            }

            taskAttempt.setLeaseExpirationTime(clock.instant().plus(leaseDuration));
            taskAttempt.incrementVersion();

            PriorityQueue<AttemptLeaseExpirationEntry> attemptLeaseExpirationEntries = attemptLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            if (attemptLeaseExpirationEntries == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no attempt lease expiration priority queue associated with it");
            }

            attemptLeaseExpirationEntries.add(new AttemptLeaseExpirationEntry(taskAttempt.getLeaseExpirationTime(), attemptId, taskAttempt.getVersion()));

            return Optional.of(taskAttempt.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<ExpiredAttemptResult> findNextExpiredAttempt(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            String compiledWorkflowId = workflowRun.getCompiledWorkflowId();

            Instant now = clock.instant();

            PriorityQueue<AttemptLeaseExpirationEntry> attemptLeaseExpirationEntries = attemptLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            if (attemptLeaseExpirationEntries == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no attempt lease expiration priority queue associated with it");
            }

            if (attemptLeaseExpirationEntries.isEmpty()) {
                return Optional.empty();
            }

            while (!(attemptLeaseExpirationEntries).isEmpty()) {
                AttemptLeaseExpirationEntry entry = attemptLeaseExpirationEntries.peek();

                String attemptId = entry.getAttemptId();

                MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

                if (taskAttempt == null) {
                    throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
                }

                if (taskAttempt.getVersion() != entry.getAttemptVersion()
                        || taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING
                        || !(taskAttempt.getLeaseExpirationTime().equals(entry.getLeaseExpirationTime()))) {
                    attemptLeaseExpirationEntries.poll();

                    continue;
                }

                if (entry.getLeaseExpirationTime().isAfter(now)) {
                    return Optional.empty();
                }

                String taskId = taskAttempt.getTaskId();

                MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

                if (taskRunStatus != TaskRunStatus.RUNNING) {
                    throw new IllegalStateException("Cannot recover expired attempt because its task '" + taskId + "' in workflow '" + workflowRunId + "' is not RUNNING");
                }

                return Optional.of(new ExpiredAttemptResult(compiledWorkflowId, taskRun.getSnapshot(), taskAttempt.getSnapshot()));
            }

            return Optional.empty();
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
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
            }

            if (!(taskAttempt.getWorkflowRunId().equals(workflowRunId)) || !(taskAttempt.getTaskId().equals(taskId))) {
                throw new IllegalStateException("Mutable task attempt '" + attemptId + "' does not belong to task '" + taskId + "' in workflow run '" + workflowRunId + "'");
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }



            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (taskRun.getVersion() != expectedTaskRunVersion) {
                return Optional.empty();
            }

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskRun.getTaskRunStatus() != TaskRunStatus.RUNNING) {
                return Optional.empty();
            }

            Map<String, Object> attemptResolvedInput = ImmutableValues.deepImmutableCopyMap(resolvedInput);
            Map<String, Object> taskRunResolvedInput = taskRun.getResolvedInput();

            if (taskRunResolvedInput == null) {
                taskRun.setResolvedInput(attemptResolvedInput);
            } else if (!(taskRunResolvedInput.equals(attemptResolvedInput))) {
                throw new IllegalStateException("Retry attempt resolved input differs from the original resolved input: workflowRunId=" + workflowRunId + "; taskId=" + taskId + "; attemptId=" + attemptId);
            }

            taskRun.incrementVersion();
            taskAttempt.incrementVersion();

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
    public Optional<TaskRunSnapshot> tryMarkAttemptSucceeded(String attemptId, String workerId, Map<String, Object> output, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (output == null) {
            throw new IllegalArgumentException("Output cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Task attempt cannot be null");
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (!(taskAttempt.getWorkerId().equals(workerId))) {
                return Optional.empty();
            }

            if (!(taskAttempt.getLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' SUCCEEDED because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            long taskRunVersion = taskRun.getVersion();

            if (taskRunVersion != expectedTaskRunVersion) {
                return Optional.empty();
            }

            Map<String, Object> immutableOutput = ImmutableValues.deepImmutableCopyMap(output);

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.SUCCEEDED);
            taskAttempt.setOutput(immutableOutput);
            taskAttempt.setTaskFailure(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.SUCCEEDED);
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setOutput(immutableOutput);
            taskRun.setLastFailure(null);
            taskRun.setNextAttemptTime(null);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> findNextPendingSuccessorProcessing(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            if (taskIdsPendingSuccessorProcessing.isEmpty()) {
                return Optional.empty();
            }

            String taskId = taskIdsPendingSuccessorProcessing.iterator().next();

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            SuccessorProcessingStatus successorProcessingStatus = taskRun.getSuccessorProcessingStatus();

            if (successorProcessingStatus != SuccessorProcessingStatus.PENDING) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' has successor processing status " + successorProcessingStatus + " even though it is in the PENDING successor processing index");
            }

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryClaimSuccessorProcessing(String workflowRunId, String taskId, String schedulerId, Instant claimTime, Instant leaseExpirationTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        if (claimTime == null) {
            throw new IllegalArgumentException("Claim time cannot be null");
        }

        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            if (!(leaseExpirationTime.isAfter(claimTime))) {
                throw new IllegalArgumentException("Successor processing lease expiration time must be after the claim time: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            if (taskRun.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            if (taskRun.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PENDING) {
                return Optional.empty();
            }

            if (taskRun.getSchedulerId() != null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PENDING successor processing is already claimed by a scheduler");
            }

            if (taskRun.getSuccessorProcessingLeaseExpirationTime() != null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PENDING successor processing already has a lease expiration time");
            }

            if (!(taskRun.getTaskRunStatus().isTerminal())) {
                throw new IllegalStateException("Task successor processing status is PENDING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PROCESSING);
            taskRun.setSchedulerId(schedulerId);
            taskRun.setSuccessorProcessingLeaseExpirationTime(leaseExpirationTime);
            taskRun.incrementVersion();

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            boolean removed = taskIdsPendingSuccessorProcessing.remove(taskId);

            if (!(removed)) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' has successor processing status PENDING but it is not in the pending successor processing index");
            }

            PriorityQueue<SuccessorProcessingLeaseExpirationEntry> successorProcessingLeaseExpirationEntries = successorProcessingLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            if (successorProcessingLeaseExpirationEntries == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no successor processing lease expiration priority queue associated with it");
            }

            successorProcessingLeaseExpirationEntries.add(new SuccessorProcessingLeaseExpirationEntry(leaseExpirationTime, workflowRunId, taskId, taskRun.getVersion()));

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryCompleteSuccessorProcessing(String workflowRunId, String taskId, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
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

            if (taskRun.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING) {
                return Optional.empty();
            }

            if (!(taskRun.getTaskRunStatus().isTerminal())) {
                throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            String schedulerId = taskRun.getSchedulerId();

            if (schedulerId == null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
            }

            if (taskRun.getSuccessorProcessingLeaseExpirationTime() == null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
            }

            if (!(taskRun.getSuccessorProcessingLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.COMPLETED);
            taskRun.setSchedulerId(null);
            taskRun.setSuccessorProcessingLeaseExpirationTime(null);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryReleaseSuccessorProcessing(String workflowRunId, String taskId, String schedulerId, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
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

            if (taskRun.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING) {
                return Optional.empty();
            }

            if (!(taskRun.getTaskRunStatus().isTerminal())) {
                throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            String currentSchedulerId = taskRun.getSchedulerId();

            if (currentSchedulerId == null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
            }

            if (!(currentSchedulerId.equals(schedulerId))) {
                return Optional.empty();
            }

            if (taskRun.getSuccessorProcessingLeaseExpirationTime() == null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
            }

            if (!(taskRun.getSuccessorProcessingLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);
            taskRun.setSchedulerId(null);
            taskRun.setSuccessorProcessingLeaseExpirationTime(null);
            taskRun.incrementVersion();

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            boolean added = taskIdsPendingSuccessorProcessing.add(taskId);

            if (!(added)) {
                throw new IllegalStateException("Tried to recover task '" + taskId + "' in workflow run '" + workflowRunId + "' with successor processing status PROCESSING, but it already existed in the pending successor processing index");
            }

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryRecoverSuccessorProcessing(String workflowRunId, String taskId, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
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

            if (taskRun.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING) {
                return Optional.empty();
            }

            if (!(taskRun.getTaskRunStatus().isTerminal())) {
                throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            String schedulerId = taskRun.getSchedulerId();

            if (schedulerId == null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
            }

            if (taskRun.getSuccessorProcessingLeaseExpirationTime() == null) {
                throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
            }

            if (taskRun.getSuccessorProcessingLeaseExpirationTime().isAfter(clock.instant())) {
                return Optional.empty();
            }

            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);
            taskRun.setSchedulerId(null);
            taskRun.setSuccessorProcessingLeaseExpirationTime(null);
            taskRun.incrementVersion();

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            boolean added = taskIdsPendingSuccessorProcessing.add(taskId);

            if (!(added)) {
                throw new IllegalStateException("Tried to recover task '" + taskId + "' in workflow run '" + workflowRunId + "' with successor processing status PROCESSING, but it already existed in the pending successor processing index");
            }

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> findNextExpiredSuccessorProcessing(String workflowRunId) {
        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                throw new IllegalStateException("Mutable workflow run cannot be null: " + workflowRunId);
            }

            PriorityQueue<SuccessorProcessingLeaseExpirationEntry> successorProcessingLeaseExpirationEntries = successorProcessingLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            if (successorProcessingLeaseExpirationEntries == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no successor processing lease expiration priority queue associated with it");
            }

            if (successorProcessingLeaseExpirationEntries.isEmpty()) {
                return Optional.empty();
            }

            Instant currentTime = clock.instant();

            while (!(successorProcessingLeaseExpirationEntries.isEmpty())) {
                SuccessorProcessingLeaseExpirationEntry entry = successorProcessingLeaseExpirationEntries.peek();

                String taskId = entry.getTaskId();

                MutableTaskRun taskRun = taskRuns.get( new TaskRunKey(entry.getWorkflowRunId(), entry.getTaskId()));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (taskRun.getVersion() != entry.getTaskVersion()
                        || taskRun.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING
                        || !(taskRun.getSuccessorProcessingLeaseExpirationTime().equals(entry.getLeaseExpirationTime()))) {
                    successorProcessingLeaseExpirationEntries.poll();

                    continue;
                }

                if (entry.getLeaseExpirationTime().isAfter(currentTime)) {
                    return Optional.empty();
                }

                return Optional.of(taskRun.getSnapshot());
            }

            return Optional.empty();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkAttemptWaitingForRetry(String attemptId, String workerId, TaskFailure taskFailure, Instant completionTime, Instant nextAttemptTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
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

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null");
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (!(taskAttempt.getWorkerId().equals(workerId))) {
                return Optional.empty();
            }

            if (!(taskAttempt.getLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' FAILED for retry because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            long taskRunVersion = taskRun.getVersion();

            if (taskRunVersion != expectedTaskRunVersion) {
                return Optional.empty();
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
            taskRun.incrementFailedExecutionCount();
            taskRun.incrementVersion();

            PriorityQueue<RetryWaitEntry> retryWaitEntries = retryWaitEntriesByWorkflowRunId.get(workflowRunId);

            if (retryWaitEntries == null) {
                throw new IllegalStateException("Workflow run has no retry wait entry priority queue associated with it: " + workflowRunId);
            }

            retryWaitEntries.add(new RetryWaitEntry(nextAttemptTime, workflowRunId, taskId, taskRun.getVersion()));

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkAttemptPermanentlyFailed(String attemptId, String workerId, TaskFailure taskFailure, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        return tryCompleteAttemptFailure(attemptId, workerId, taskFailure, completionTime, TaskRunStatus.FAILED, expectedTaskRunVersion, expectedTaskAttemptVersion);
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkAttemptRequiresAttention(String attemptId, String workerId, TaskFailure taskFailure, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        return tryCompleteAttemptFailure(attemptId, workerId, taskFailure, completionTime, TaskRunStatus.REQUIRES_ATTENTION, expectedTaskRunVersion, expectedTaskAttemptVersion);
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkTaskFailedBeforeAttempt(String workflowRunId, String taskId, TaskFailure taskFailure, Instant completionTime, long expectedVersion) {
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

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            if (taskRun.getTaskRunStatus() != TaskRunStatus.READY) {
                return Optional.empty();
            }

            if (taskRun.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            taskRun.setTaskRunStatus(TaskRunStatus.FAILED);
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setLastFailure(taskFailure);
            taskRun.setCompletionTime(completionTime);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskAttemptSnapshotResult> tryRecoverExpiredAttemptForRetry(String attemptId, TaskFailure taskFailure, Instant completionTime, Instant nextAttemptTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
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

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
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

            if (taskAttemptStatus != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (taskAttempt.getLeaseExpirationTime().isAfter(clock.instant())) {
                return Optional.empty();
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' ABANDONED because task '" + taskId + "' in workflow run '" + workflowRunId + "' is " + taskRunStatus);
            }

            if (taskRun.getVersion() != expectedTaskRunVersion) {
                return Optional.empty();
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.ABANDONED);

            taskAttempt.setTaskFailure(taskFailure);
            taskAttempt.setOutput(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.RETRY_WAIT);

            taskRun.setLastFailure(taskFailure);
            taskRun.setNextAttemptTime(nextAttemptTime);
            taskRun.setOutput(null);
            taskRun.incrementLeaseRecoveryCount();
            taskRun.incrementVersion();

            PriorityQueue<RetryWaitEntry> retryWaitEntries = retryWaitEntriesByWorkflowRunId.get(workflowRunId);

            if (retryWaitEntries == null) {
                throw new IllegalStateException("Workflow run has no retry wait entry priority queue associated with it: " + workflowRunId);
            }

            retryWaitEntries.add(new RetryWaitEntry(nextAttemptTime, workflowRunId, taskId, taskRun.getVersion()));

            return Optional.of(new TaskAttemptSnapshotResult(taskRun.getSnapshot(), taskAttempt.getSnapshot()));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskAttemptSnapshotResult> tryRecoverExpiredAttemptForPermanentFailure(String attemptId, TaskFailure taskFailure, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (taskFailure == null) {
            throw new IllegalArgumentException("Task failure cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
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
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (taskAttempt.getLeaseExpirationTime().isAfter(clock.instant())) {
                return Optional.empty();
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' ABANDONED because task '" + taskId + "' in workflow run '" + workflowRunId + "' is " + taskRunStatus);
            }

            if (taskRun.getVersion() != expectedTaskRunVersion) {
                return Optional.empty();
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.ABANDONED);

            taskAttempt.setTaskFailure(taskFailure);
            taskAttempt.setOutput(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.FAILED);
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setLastFailure(taskFailure);
            taskRun.setOutput(null);
            taskRun.setNextAttemptTime(null);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementLeaseRecoveryCount();
            taskRun.incrementVersion();

            return Optional.of(new TaskAttemptSnapshotResult(taskRun.getSnapshot(), taskAttempt.getSnapshot()));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkTaskSkipped(String workflowRunId, String taskId, TaskSkipType taskSkipType, String skipReason, Instant completionTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (taskSkipType == null) {
            throw new IllegalArgumentException("Task skip type cannot be null");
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
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setTaskSkipType(taskSkipType);
            taskRun.setSkipReason(skipReason);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkTaskCancelledBeforeAttempt(String workflowRunId, String taskId, String cancellationReason, Instant completionTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (cancellationReason == null || cancellationReason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason cannot be null or blank");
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

            if (taskRun.getVersion() != expectedVersion) {
                return Optional.empty();
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.PENDING && taskRunStatus != TaskRunStatus.READY) {
                return Optional.empty();
            }

            Set<String> workflowReadyTaskIds = readyTaskIdsByWorkflowRunId.get(workflowRunId);

            if (workflowReadyTaskIds == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not have a ready task ids set associated with it");
            }

            if (taskRun.getTaskRunStatus() == TaskRunStatus.READY) {
                workflowReadyTaskIds.remove(taskId);
            }

            taskRun.setTaskRunStatus(TaskRunStatus.CANCELLED);
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setCancellationReason(cancellationReason);
            taskRun.setCompletionTime(completionTime);
            taskRun.setNextAttemptTime(null);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<TaskRunSnapshot> tryMarkAttemptCancelled(String attemptId, String workerId, String cancellationReason, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (cancellationReason == null || cancellationReason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason cannot be null or blank");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null");
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (!(taskAttempt.getWorkerId().equals(workerId))) {
                return Optional.empty();
            }

            if (!(taskAttempt.getLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' FAILED for retry because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            long taskRunVersion = taskRun.getVersion();

            if (taskRunVersion != expectedTaskRunVersion) {
                return Optional.empty();
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.FAILED);

            taskAttempt.setCancellationReason(cancellationReason);
            taskAttempt.setOutput(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.CANCELLED);
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setCancellationReason(cancellationReason);
            taskRun.setOutput(null);
            taskRun.setNextAttemptTime(null);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }

    public Optional<TaskAttemptSnapshotResult> tryReleaseUndispatchedAttempt(String attemptId, String workerId, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
        }

        lock.lock();

        try {
            MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

            if (taskAttempt == null) {
                throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (!(workerId.equals(taskAttempt.getWorkerId()))) {
                return Optional.empty();
            }

            String workflowRunId = taskAttempt.getWorkflowRunId();
            String taskId = taskAttempt.getTaskId();

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            if (taskRun.getTaskRunStatus() != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot release undispatched attempt '" + attemptId + "' because task '" + taskId + "' in workflow run '" + workflowRunId + "' is not RUNNING");
            }

            if (taskRun.getVersion() != expectedTaskRunVersion) {
                return Optional.empty();
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.ABANDONED);

            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.setWorkerId(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(TaskRunStatus.READY);
            taskRun.incrementVersion();

            Set<String> workflowReadyTaskIds = readyTaskIdsByWorkflowRunId.get(workflowRunId);

            if (workflowReadyTaskIds == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' has no ready task ids set associated with is");
            }

            workflowReadyTaskIds.add(taskId);

            return Optional.of(new TaskAttemptSnapshotResult(taskRun.getSnapshot(), taskAttempt.getSnapshot()));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public WorkflowCompletionResult tryCompleteWorkflowRun(String workflowRunId, Instant currentTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (currentTime == null) {
            throw new IllegalArgumentException("Current time cannot be null");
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

            if (workflowRun.getVersion() != expectedVersion) {
                return WorkflowCompletionResult.conflict();
            }

            if (workflowRun.getWorkflowRunStatus() != WorkflowRunStatus.RUNNING) {
                return WorkflowCompletionResult.conflict();
            }

            Set<String> workflowTaskIds = taskIdsByWorkflowRunId.get(workflowRunId);

            if (workflowTaskIds == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not have a task ids set associated with it");
            }

            boolean anyRquiresAttention = false;
            boolean anyFailed = false;
            boolean anyCancelled = false;

            String cancellationReason = null;

            for (String taskId : taskIdsByWorkflowRunId.get(workflowRunId)) {
                MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

                switch (taskRunStatus) {
                    case PENDING, READY, RUNNING, RETRY_WAIT:
                        return WorkflowCompletionResult.notReady(workflowRun.getSnapshot());
                    case REQUIRES_ATTENTION:
                        anyRquiresAttention = true;
                        break;
                    case FAILED:
                        anyFailed = true;
                        break;
                    case CANCELLED:
                        anyCancelled = true;
                        cancellationReason = taskRun.getCancellationReason();
                        break;
                    case SUCCEEDED, SKIPPED:
                        break;
                    default:
                        throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' has unrecognized task run status: " + taskRunStatus);
                }

                SuccessorProcessingStatus successorProcessingStatus = taskRun.getSuccessorProcessingStatus();

                if (successorProcessingStatus == SuccessorProcessingStatus.PENDING || successorProcessingStatus == SuccessorProcessingStatus.PROCESSING) {
                    return WorkflowCompletionResult.notReady(workflowRun.getSnapshot());
                }
            }

            WorkflowRunStatus terminalStatus;

            if (anyRquiresAttention) {
                terminalStatus = WorkflowRunStatus.REQUIRES_ATTENTION;
            } else if (anyFailed) {
                terminalStatus = WorkflowRunStatus.FAILED;
            } else if (anyCancelled) {
                terminalStatus = WorkflowRunStatus.CANCELLED;
            } else {
                terminalStatus = WorkflowRunStatus.SUCCEEDED;
            }

            workflowRun.setWorkflowRunStatus(terminalStatus);
            workflowRun.setCompletionTime(currentTime);
            workflowRun.setCancellationReason(cancellationReason);
            workflowRun.incrementVersion();

            return WorkflowCompletionResult.completed(workflowRun.getSnapshot());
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
                TaskRunKey taskRunKey = new TaskRunKey(workflowRunId, taskId);

                List<String> taskRunAttemptIds = attemptIdsByTaskRunKey.get(taskRunKey);

                for (String attemptId : taskRunAttemptIds) {
                    MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

                    if (taskAttempt.getTaskAttemptStatus() == TaskAttemptStatus.RUNNING) {
                        taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.FAILED);
                        taskAttempt.setCancellationReason(cancellationReason);
                        taskAttempt.setCompletionTime(completionTime);
                        taskAttempt.setLeaseExpirationTime(null);
                        taskAttempt.incrementVersion();
                    }
                }

                MutableTaskRun taskRun = taskRuns.get(taskRunKey);

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

                if (taskRunStatus.isTerminal()) {
                    continue;
                }

                taskRun.setTaskRunStatus(TaskRunStatus.CANCELLED);
                taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

                LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

                if (taskIdsPendingSuccessorProcessing == null) {
                    throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
                }

                taskIdsPendingSuccessorProcessing.add(taskId);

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

    @Override
    public List<Instant> getWorkflowWakeUpTimes(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        lock.lock();

        try {
            Set<Instant> workflowWakeUpTimes = new LinkedHashSet<>();

            PriorityQueue<RetryWaitEntry> workflowRunRetryWaitEntries = retryWaitEntriesByWorkflowRunId.get(workflowRunId);

            for (RetryWaitEntry retryWaitEntry : workflowRunRetryWaitEntries) {
                String taskId = retryWaitEntry.getTaskId();

                MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                Instant nextAttemptTime = taskRun.getNextAttemptTime();

                if (nextAttemptTime == null) {
                    throw new IllegalStateException("Task in RETRY_WAIT has no next attempt time: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (
                        taskRun.getVersion() != retryWaitEntry.getVersion()
                                || taskRun.getTaskRunStatus() != TaskRunStatus.RETRY_WAIT
                                || !(taskRun.getNextAttemptTime().equals(retryWaitEntry.getNextAttemptTime()))
                ) {
                    continue;
                }

                workflowWakeUpTimes.add(retryWaitEntry.getNextAttemptTime());
            }

            PriorityQueue<AttemptLeaseExpirationEntry> attemptLeaseExpirationEntries = attemptLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            for (AttemptLeaseExpirationEntry attemptLeaseExpirationEntry : attemptLeaseExpirationEntries) {
                String attemptId = attemptLeaseExpirationEntry.getAttemptId();

                MutableTaskAttempt taskAttempt = taskAttempts.get(attemptId);

                if (taskAttempt == null) {
                    throw new IllegalStateException("Mutable task attempt cannot be null: " + attemptId);
                }

                Instant leaseExpirationTime = attemptLeaseExpirationEntry.getLeaseExpirationTime();

                if (taskAttempt.getVersion() != attemptLeaseExpirationEntry.getAttemptVersion()
                        || taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING
                        || !(taskAttempt.getLeaseExpirationTime().equals(leaseExpirationTime))) {
                    continue;
                }

                workflowWakeUpTimes.add(leaseExpirationTime);
            }

            PriorityQueue<SuccessorProcessingLeaseExpirationEntry> successorProcessingLeaseExpirationEntries = successorProcessingLeaseExpirationEntriesByWorkflowRunId.get(workflowRunId);

            for (SuccessorProcessingLeaseExpirationEntry successorProcessingLeaseExpirationEntry : successorProcessingLeaseExpirationEntries) {
                String taskId = successorProcessingLeaseExpirationEntry.getTaskId();

                MutableTaskRun taskRun = taskRuns.get( new TaskRunKey(workflowRunId, taskId));

                if (taskRun == null) {
                    throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                Instant leaseExpirationTime = successorProcessingLeaseExpirationEntry.getLeaseExpirationTime();

                if (taskRun.getVersion() != successorProcessingLeaseExpirationEntry.getTaskVersion()
                        || taskRun.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING
                        || !(taskRun.getSuccessorProcessingLeaseExpirationTime().equals(leaseExpirationTime))) {
                    continue;
                }

                workflowWakeUpTimes.add(leaseExpirationTime);
            }

            return new ArrayList<>(workflowWakeUpTimes);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Set<String> renewWorkflowRunLeases(String schedulerId, Duration schedulerLeaseDuration) {
        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        if (schedulerLeaseDuration == null) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be null");
        }

        long schedulerLeaseDurationMs = schedulerLeaseDuration.toMillis();

        if (schedulerLeaseDurationMs < 1) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be less than 1 millisecond");
        }

        lock.lock();

        try {
            Instant currentTime = clock.instant();
            Instant leaseExpirationTime = currentTime.plusMillis(schedulerLeaseDurationMs);
            Set<String> renewedWorkflowRunIds = new HashSet<>();

            for (MutableWorkflowRun workflowRun : workflowRuns.values()) {
                WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();
                Instant currentLeaseExpirationTime = workflowRun.getSchedulerLeaseExpirationTime();

                if ((workflowRunStatus == WorkflowRunStatus.CREATED || workflowRunStatus == WorkflowRunStatus.RUNNING)
                        && schedulerId.equals(workflowRun.getSchedulerId())
                        && currentLeaseExpirationTime != null
                        && currentLeaseExpirationTime.isAfter(currentTime)) {
                    workflowRun.setSchedulerLeaseExpirationTime(leaseExpirationTime);
                    renewedWorkflowRunIds.add(workflowRun.getWorkflowRunId());
                }
            }

            return renewedWorkflowRunIds;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public List<String> getLeasedWorkflowRunIds(String schedulerId) {
        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        lock.lock();

        try {
            Instant currentTime = clock.instant();
            List<String> leasedWorkflowRunIds = new ArrayList<>();

            for (MutableWorkflowRun workflowRun : workflowRuns.values()) {
                WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();
                Instant schedulerLeaseExpirationTime = workflowRun.getSchedulerLeaseExpirationTime();

                if ((workflowRunStatus == WorkflowRunStatus.CREATED || workflowRunStatus == WorkflowRunStatus.RUNNING)
                        && schedulerId.equals(workflowRun.getSchedulerId())
                        && schedulerLeaseExpirationTime != null
                        && schedulerLeaseExpirationTime.isAfter(currentTime)) {
                    leasedWorkflowRunIds.add(workflowRun.getWorkflowRunId());
                }
            }

            return leasedWorkflowRunIds;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public List<String> tryClaimExpiredWorkflowRuns(String schedulerId, Duration schedulerLeaseDuration, int limit) {
        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        if (schedulerLeaseDuration == null) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be null");
        }

        long schedulerLeaseDurationMs = schedulerLeaseDuration.toMillis();

        if (schedulerLeaseDurationMs < 1) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be less than 1 millisecond");
        }

        if (limit < 1) {
            throw new IllegalArgumentException("Expired workflow runs claim limit cannot be less than 1");
        }

        lock.lock();

        try {
            Instant currentTime = clock.instant();
            Instant schedulerLeaseExpirationTime = currentTime.plusMillis(schedulerLeaseDurationMs);
            List<MutableWorkflowRun> candidates = new ArrayList<>();

            for (MutableWorkflowRun workflowRun : workflowRuns.values()) {
                WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();
                Instant currentLeaseExpirationTime = workflowRun.getSchedulerLeaseExpirationTime();

                if ((workflowRunStatus == WorkflowRunStatus.CREATED || workflowRunStatus == WorkflowRunStatus.RUNNING)
                        && (currentLeaseExpirationTime == null || !(currentLeaseExpirationTime.isAfter(currentTime)))) {
                    candidates.add(workflowRun);
                }
            }

            candidates.sort(
                    Comparator.comparing(MutableWorkflowRun::getSchedulerLeaseExpirationTime, Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(MutableWorkflowRun::getWorkflowRunId)
            );

            List<String> claimedWorkflowRunIds = new ArrayList<>();

            for (MutableWorkflowRun workflowRun : candidates) {
                if (claimedWorkflowRunIds.size() >= limit) {
                    break;
                }

                workflowRun.setSchedulerId(schedulerId);
                workflowRun.setSchedulerLeaseExpirationTime(schedulerLeaseExpirationTime);
                workflowRun.incrementSchedulerLeaseRound();

                claimedWorkflowRunIds.add(workflowRun.getWorkflowRunId());
            }

            return claimedWorkflowRunIds;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean leasesWorkflowRun(String workflowRunId, String schedulerId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        lock.lock();

        try {
            MutableWorkflowRun workflowRun = workflowRuns.get(workflowRunId);

            if (workflowRun == null) {
                return false;
            }

            WorkflowRunStatus workflowRunStatus = workflowRun.getWorkflowRunStatus();
            Instant schedulerLeaseExpirationTime = workflowRun.getSchedulerLeaseExpirationTime();

            return (workflowRunStatus == WorkflowRunStatus.CREATED || workflowRunStatus == WorkflowRunStatus.RUNNING)
                    && schedulerId.equals(workflowRun.getSchedulerId())
                    && schedulerLeaseExpirationTime != null
                    && schedulerLeaseExpirationTime.isAfter(clock.instant());
        } finally {
            lock.unlock();
        }
    }

    private Optional<TaskRunSnapshot> tryCompleteAttemptFailure(String attemptId, String workerId, TaskFailure taskFailure, Instant completionTime, TaskRunStatus terminalTaskStatus, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (taskFailure == null) {
            throw new IllegalArgumentException("Task failure cannot be null");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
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

            if (taskAttempt.getTaskAttemptStatus() != TaskAttemptStatus.RUNNING) {
                return Optional.empty();
            }

            if (taskAttempt.getVersion() != expectedTaskAttemptVersion) {
                return Optional.empty();
            }

            if (!(taskAttempt.getWorkerId().equals(workerId))) {
                return Optional.empty();
            }

            if (!(taskAttempt.getLeaseExpirationTime().isAfter(clock.instant()))) {
                return Optional.empty();
            }

            MutableTaskRun taskRun = taskRuns.get(new TaskRunKey(workflowRunId, taskId));

            if (taskRun == null) {
                throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
            }

            TaskRunStatus taskRunStatus = taskRun.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' FAILED for retry because task '" + taskId + "' in workflow run '" + workflowRunId + "' has status " + taskRunStatus);
            }

            long taskRunVersion = taskRun.getVersion();

            if (taskRunVersion != expectedTaskRunVersion) {
                return Optional.empty();
            }

            taskAttempt.setTaskAttemptStatus(TaskAttemptStatus.FAILED);

            taskAttempt.setTaskFailure(taskFailure);
            taskAttempt.setOutput(null);
            taskAttempt.setCompletionTime(completionTime);
            taskAttempt.setLeaseExpirationTime(null);
            taskAttempt.incrementVersion();

            taskRun.setTaskRunStatus(terminalTaskStatus);
            taskRun.setSuccessorProcessingStatus(SuccessorProcessingStatus.PENDING);

            LinkedHashSet<String> taskIdsPendingSuccessorProcessing = taskIdsPendingSuccessorProcessingByWorkflowRunId.get(workflowRunId);

            if (taskIdsPendingSuccessorProcessing == null) {
                throw new IllegalStateException("Workflow run has no pending successor processing task id set associated with it: " + workflowRunId);
            }

            taskIdsPendingSuccessorProcessing.add(taskId);

            taskRun.setLastFailure(taskFailure);
            taskRun.setOutput(null);
            taskRun.setNextAttemptTime(null);
            taskRun.setCompletionTime(completionTime);
            taskRun.incrementFailedExecutionCount();
            taskRun.incrementVersion();

            return Optional.of(taskRun.getSnapshot());
        } finally {
            lock.unlock();
        }
    }
}