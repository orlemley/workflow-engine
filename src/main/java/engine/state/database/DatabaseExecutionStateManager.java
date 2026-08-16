package engine.state.database;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import engine.execution.TaskFailure;
import engine.hash.CompiledWorkflowHasher;
import engine.state.*;
import com.fasterxml.jackson.core.type.TypeReference;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

public class DatabaseExecutionStateManager implements ExecutionStateManager {
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final CompiledWorkflowHasher compiledWorkflowHasher;

    public DatabaseExecutionStateManager(DataSource dataSource, ObjectMapper objectMapper, Clock clock, CompiledWorkflowHasher compiledWorkflowHasher) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source cannot be null");
        }

        if (objectMapper == null) {
            throw new IllegalArgumentException("Object mapper cannot be null");
        }

        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        if (compiledWorkflowHasher == null) {
            throw new IllegalArgumentException("Compiled workflow hasher cannot be null");
        }

        this.dataSource = dataSource;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.compiledWorkflowHasher = compiledWorkflowHasher;
    }

    @Override
    public WorkflowRunSnapshot getWorkflowRun(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT
                    workflow_run_id,
                    compiled_workflow_run_id,
                    workflow_run_status,
                    creation_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    version
                FROM workflow_runs
                WHERE workflow_run_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return null;
                }

                return mapWorkflowRunSnapshot(resultSet);
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
                SELECT
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    idempotency_ket,
                    resolved_input,
                    output,
                    last_failure,
                    scheduler_id,
                    successor_processing_lease_expiration_time,
                    next_attempt_time,
                    creation_time,
                    ready_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    skip_reason,
                    version
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND task_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, workflowRunId);
            statement.setString(2, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return null;
                }

                return mapTaskRunSnapshot(resultSet);
            }


        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Map<String, TaskRunSnapshot> getTaskRuns(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    idempotency_ket,
                    resolved_input,
                    output,
                    last_failure,
                    scheduler_id,
                    successor_processing_lease_expiration_time,
                    next_attempt_time,
                    creation_time,
                    ready_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    skip_reason,
                    version
                FROM task_runs
                WHERE workflow_run_id = ?
                ORDER BY task_id
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                Map<String, TaskRunSnapshot> taskRuns = new LinkedHashMap<>();

                if (!(resultSet.next())) {
                    if (!(workflowRunExists(workflowRunId))) {
                        throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                    }
                } else {
                    do {
                        taskRuns.put(resultSet.getString("task_id"), mapTaskRunSnapshot(resultSet));
                    } while (resultSet.next());
                }

                return taskRuns;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<TaskRunSnapshot> findNextReadyTask(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    idempotency_ket,
                    resolved_input,
                    output,
                    last_failure,
                    scheduler_id,
                    successor_processing_lease_expiration_time,
                    next_attempt_time,
                    creation_time,
                    ready_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    skip_reason,
                    version
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND task_run_status = 'READY'
                ORDER BY ready_time, task_id
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, workflowRunId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!(workflowRunExists(workflowRunId))) {
                        throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                return Optional.of(mapTaskRunSnapshot(resultSet));
            }


        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
                UPDATE task_attempts AS a
                SET
                    lease_expiration_time = ?
                    version = version + 1
                WHERE task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND worker_id = ?
                    AND lease_expiration_time > ?
                    AND EXISTS (
                        SELECT 1
                        FROM task_runs AS t
                        WHERE t.workflow_run_id = a.workflow_run_id
                            AND t.task_id = a.task_id
                            AND t.task_run_status = 'RUNNING'
                    )
                RETURNING
                    a.attempt_id,
                    a.workflow_run_id,
                    a.task_id,
                    a.attempt_number,
                    a.task_attempt_status,
                    a.start_time,
                    a.creation_time,
                    a.output,
                    a.worker_id,
                    a.lease_expiration_time,
                    a.version
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, clock.instant().plus(leaseDuration));
            statement.setLong(2, expectedVersion);
            statement.setString(3, workerId);
            statement.setObject(4, clock.instant());

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    String workflowRunId = resultSet.getObject("workflow_run_id", UUID.class).toString();
                    String taskId = resultSet.getString("task_id");

                    if (!(taskRunExists(workflowRunId, taskId))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.of(mapTaskAttemptSnapshot(resultSet));
                } else if (!(taskAttemptExists(attemptId))) {
                    throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                } else {
                    return Optional.empty();
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<ExpiredAttemptResult> findNextExpiredAttempt(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT
                     w.compiled_workflow_id AS w_compiled_workflow_id,
                     t.workflow_run_id AS t_workflow_run_id,
                     t.task_id AS t_task_id,
                     t.task_run_status AS t_task_run_status,
                     t.successor_processing_status AS t_successor_processing_status,
                     t.attempt_count AS t_attempt_count,
                     t.idempotency_ket AS t_idempotency_ket,
                     t.resolved_input AS t_resolved_input,
                     t.output AS t_output,
                     t.last_failure AS t_last_failure,
                     t.scheduler_id AS t_scheduler_id,
                     t.successor_processing_lease_expiration_time AS t_successor_processing_lease_expiration_time,
                     t.next_attempt_time AS t_next_attempt_time,
                     t.creation_time AS t_creation_time,
                     t.ready_time AS t_ready_time,
                     t.start_time AS t_start_time,
                     t.completion_time AS t_completion_time,
                     t.cancellation_reason AS t_cancellation_reason,
                     t.skip_reason AS t_skip_reason,
                     t.version AS t_version,
                     a.attempt_id AS a_attempt_id,
                     a.workflow_run_id AS a_workflow_run_id,
                     a.task_id AS a_task_id,
                     a.attempt_number AS a_attempt_number,
                     a.task_attempt_status AS a_task_attempt_status,
                     a.start_time AS a_start_time,
                     a.creation_time AS a_creation_time,
                     a.output AS a_output,
                     a.worker_id AS a_worker_id,
                     a.lease_expiration_time AS a_lease_expiration_time,
                     a.version AS a_version
                FROM 
                    task_attempts a
                    INNER JOIN task_runs t
                        ON a.workflow_id = t.workflow_id
                        AND a.task_id = t.task_id
                    INNER JOIN workflow_runs w
                        ON w.workflow_id = a.workflow_id
                WHERE a.workflow_run_id = ?
                    AND a.task_attempt_status = 'RUNNING'
                    AND a.lease_expiration_time <= ?
                ORDER BY a.lease_expiration_time, a.attempt_id
                LIMIT 1
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, workflowRunId);
            statement.setObject(2, clock.instant());

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!workflowRunExists(workflowRunId)) {
                        throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                return Optional.of(new ExpiredAttemptResult(resultSet.getObject("compiled_workflow_id", UUID.class).toString(), mapTaskRunSnapshot(resultSet, "t_"), mapTaskAttemptSnapshot(resultSet, "a_")));
            }


        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public TaskAttemptSnapshot getAttempt(String attemptId) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        String sql = """
                SELECT
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    creation_time,
                    output,
                    worker_id,
                    lease_expiration_time,
                    version
                FROM task_attempts
                WHERE attempt_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, attemptId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return null;
                }

                return mapTaskAttemptSnapshot(resultSet);
            }


        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public List<TaskAttemptSnapshot> getTaskAttempts(String workflowRunId, String taskId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (!(taskRunExists(workflowRunId, taskId))) {
            throw new IllegalStateException("Mutable task run cannot be null: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
        }

        String sql = """
                SELECT
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    creation_time,
                    output,
                    worker_id,
                    lease_expiration_time,
                    version
                FROM task_attempts
                WHERE workflow_run_id = ?
                    AND task_id = ?
                ORDER BY attempt_number
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<TaskAttemptSnapshot> taskAttempts = new ArrayList<>();

                if (!(resultSet.next())) {
                    if (!(taskRunExists(workflowRunId, taskId))) {
                        throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }
                } else {
                    do {
                        taskAttempts.add(mapTaskAttemptSnapshot(resultSet));
                    } while (resultSet.next());
                }

                return taskAttempts;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<TaskRunSnapshot> findNextPendingSuccessorProcessing(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    idempotency_ket,
                    resolved_input,
                    output,
                    last_failure,
                    scheduler_id,
                    successor_processing_lease_expiration_time,
                    next_attempt_time,
                    creation_time,
                    ready_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    skip_reason,
                    version
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND successor_processing_status = 'PENDING'
                ORDER BY completion_time, task_id
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, workflowRunId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!(workflowRunExists(workflowRunId))) {
                        throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                } else {
                    return Optional.of(mapTaskRunSnapshot(resultSet));
                }
            }


        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
        UPDATE task_runs
        SET
            successor_processing_status = 'PROCESSING',
            scheduler_id = ?,
            successor_processing_lease_expiration_time = ?,
            version = version + 1
        WHERE workflow_run_id = ?
          AND task_id = ?
          AND version = ?
          AND successor_processing_status = 'PENDING'
        RETURNING
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            idempotency_ket,
            resolved_input,
            output,
            last_failure,
            scheduler_id,
            successor_processing_lease_expiration_time,
            next_attempt_time,
            creation_time,
            ready_time,
            start_time,
            completion_time,
            cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, schedulerId);
            statement.setObject(2, leaseExpirationTime);
            statement.setString(3, workflowRunId);
            statement.setString(4, taskId);
            statement.setLong(5, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next()))  {
                    if (!(taskRunExists(workflowRunId, taskId))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                if (resultSet.getString("scheduler_id") != null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PENDING successor processing is already claimed by a scheduler");
                }

                if (resultSet.getObject("successor_processing_lease_expiration_time", Instant.class) != null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PENDING successor processing already has a lease expiration time");
                }

                if (!(TaskRunStatus.valueOf(resultSet.getString("task_run_status")).isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PENDING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                connection.rollback();

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
        UPDATE task_runs
        SET
            successor_processing_status = 'COMPLETED',
            scheduler_id = NULL,
            successor_processing_lease_expiration_time = NULL,
            version = version + 1
        WHERE workflow_run_id = ?
          AND task_id = ?
          AND version = ?
          AND successor_processing_status = 'PROCESSING'
        RETURNING
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            idempotency_ket,
            resolved_input,
            output,
            last_failure,
            scheduler_id,
            successor_processing_lease_expiration_time,
            next_attempt_time,
            creation_time,
            ready_time,
            start_time,
            completion_time,
            cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, workflowRunId);
            statement.setString(2, taskId);
            statement.setLong(3, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next()))  {
                    if (!(taskRunExists(workflowRunId, taskId))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                if (!(TaskRunStatus.valueOf(resultSet.getString("task_run_status")).isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (resultSet.getString("scheduler_id") == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
                }

                Instant successorProcessingLeaseExpirationTime = resultSet.getObject("successor_processing_lease_expiration_time", Instant.class);

                if (successorProcessingLeaseExpirationTime == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
                }

                if (!(successorProcessingLeaseExpirationTime.isAfter(clock.instant()))) {
                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                connection.rollback();

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
        UPDATE task_runs
        SET
            successor_processing_status = 'PENDING',
            scheduler_id = NULL,
            successor_processing_lease_expiration_time = NULL,
            version = version + 1
        WHERE workflow_run_id = ?
          AND task_id = ?
          AND version = ?
          AND successor_processing_status = 'PROCESSING'
        RETURNING
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            idempotency_ket,
            resolved_input,
            output,
            last_failure,
            scheduler_id,
            successor_processing_lease_expiration_time,
            next_attempt_time,
            creation_time,
            ready_time,
            start_time,
            completion_time,
            cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, workflowRunId);
            statement.setString(2, taskId);
            statement.setLong(3, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next()))  {
                    if (!(taskRunExists(workflowRunId, taskId))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                if (!(TaskRunStatus.valueOf(resultSet.getString("task_run_status")).isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                String currentSchedulerId = resultSet.getString("scheduler_id");

                if (currentSchedulerId == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
                }

                if (!(currentSchedulerId.equals(schedulerId))) {
                    return Optional.empty();
                }

                Instant successorProcessingLeaseExpirationTime = resultSet.getObject("successor_processing_lease_expiration_time", Instant.class);

                if (successorProcessingLeaseExpirationTime == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
                }

                if (!(successorProcessingLeaseExpirationTime.isAfter(clock.instant()))) {
                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                connection.rollback();

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
        UPDATE task_runs
        SET
            successor_processing_status = 'PENDING',
            scheduler_id = NULL,
            successor_processing_lease_expiration_time = NULL,
            version = version + 1
        WHERE workflow_run_id = ?
          AND task_id = ?
          AND version = ?
          AND successor_processing_status = 'PROCESSING'
        RETURNING
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            idempotency_ket,
            resolved_input,
            output,
            last_failure,
            scheduler_id,
            successor_processing_lease_expiration_time,
            next_attempt_time,
            creation_time,
            ready_time,
            start_time,
            completion_time,
            cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, workflowRunId);
            statement.setString(2, taskId);
            statement.setLong(3, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next()))  {
                    if (!(taskRunExists(workflowRunId, taskId))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                if (!(TaskRunStatus.valueOf(resultSet.getString("task_run_status")).isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (resultSet.getString("scheduler_id") == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
                }

                Instant successorProcessingLeaseExpirationTime = resultSet.getObject("successor_processing_lease_expiration_time", Instant.class);

                if (successorProcessingLeaseExpirationTime == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
                }

                if (successorProcessingLeaseExpirationTime.isAfter(clock.instant())) {
                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                connection.rollback();

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean workflowRunExists(String workflowRunId) {
        String sql = """
                SELECT 1
                FROM workflow_runs
                WHERE workflow_run_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean taskRunExists(String workflowRunId, String taskId) {
        String sql = """
                SELECT 1
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND task_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean taskAttemptExists(String attemptId) {
        String sql = """
                SELECT 1
                FROM task_attempts
                WHERE attempt_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, attemptId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private WorkflowRunSnapshot mapWorkflowRunSnapshot(ResultSet resultSet) throws SQLException {
        return new WorkflowRunSnapshot(
                resultSet.getObject("workflow_run_id", UUID.class).toString(),
                resultSet.getObject("compiled_workflow_id", UUID.class).toString(),
                WorkflowRunStatus.valueOf(resultSet.getString("workflow_run_status")),
                resultSet.getObject("creation_time", Instant.class),
                resultSet.getObject("start_time", Instant.class),
                resultSet.getObject("completion_time", Instant.class),
                resultSet.getString("cancellation_reason"),
                resultSet.getLong("version")
        );
    }

    private WorkflowRunSnapshot mapWorkflowRunSnapshot(ResultSet resultSet, String prefix) throws SQLException {
        return new WorkflowRunSnapshot(
                resultSet.getObject(prefix + "workflow_run_id", UUID.class).toString(),
                resultSet.getObject(prefix + "compiled_workflow_id", UUID.class).toString(),
                WorkflowRunStatus.valueOf(resultSet.getString(prefix + "workflow_run_status")),
                resultSet.getObject(prefix + "creation_time", Instant.class),
                resultSet.getObject(prefix + "start_time", Instant.class),
                resultSet.getObject(prefix + "completion_time", Instant.class),
                resultSet.getString(prefix + "cancellation_reason"),
                resultSet.getLong(prefix + "version")
        );
    }

    private TaskRunSnapshot mapTaskRunSnapshot(ResultSet resultSet) throws SQLException {
        String resolvedInputJsonString = resultSet.getString("resolved_input");
        String outputJsonString = resultSet.getString("output");
        String lastFailureJsonString = resultSet.getString("last_failure");

        Map<String, Object> resolvedInput;
        Map<String, Object> output;
        TaskFailureJson taskFailureJson;

        try {
            resolvedInput = objectMapper.readValue(resolvedInputJsonString, new TypeReference<Map<String, Object>>() {});
            output = objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            taskFailureJson = objectMapper.readValue(lastFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure lastFailure = new TaskFailure(
                taskFailureJson.type,
                taskFailureJson.phase,
                taskFailureJson.retryability,
                taskFailureJson.code,
                taskFailureJson.message,
                taskFailureJson.exceptionType,
                taskFailureJson.details
        );

        return new TaskRunSnapshot(
                resultSet.getObject("workflow_run_id", UUID.class).toString(),
                resultSet.getString("task_id"),
                TaskRunStatus.valueOf(resultSet.getString("task_run_status")),
                SuccessorProcessingStatus.valueOf(resultSet.getString("successor_processing_status")),
                resultSet.getInt("attempt_count"),
                resultSet.getString("idempotency_key"),
                resolvedInput,
                output,
                lastFailure,
                resultSet.getString("scheduler_id"),
                resultSet.getObject("successor_processing_lease_expiration_time", Instant.class),
                resultSet.getObject("next_attempt_time", Instant.class),
                resultSet.getObject("creation_time", Instant.class),
                resultSet.getObject("ready_time", Instant.class),
                resultSet.getObject("start_time", Instant.class),
                resultSet.getObject("completion_time", Instant.class),
                resultSet.getString("cancellation_reason"),
                resultSet.getString("skip_reason"),
                resultSet.getLong("version")
        );
    }

    private TaskRunSnapshot mapTaskRunSnapshot(ResultSet resultSet, String prefix) throws SQLException {
        String resolvedInputJsonString = resultSet.getString("resolved_input");
        String outputJsonString = resultSet.getString(prefix + "output");
        String lastFailureJsonString = resultSet.getString(prefix + "last_failure");

        Map<String, Object> resolvedInput;
        Map<String, Object> output;
        TaskFailureJson taskFailureJson;

        try {
            resolvedInput = objectMapper.readValue(resolvedInputJsonString, new TypeReference<Map<String, Object>>() {});
            output = objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            taskFailureJson = objectMapper.readValue(lastFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure lastFailure = new TaskFailure(
                taskFailureJson.type,
                taskFailureJson.phase,
                taskFailureJson.retryability,
                taskFailureJson.code,
                taskFailureJson.message,
                taskFailureJson.exceptionType,
                taskFailureJson.details
        );

        return new TaskRunSnapshot(
                resultSet.getObject(prefix + "workflow_run_id", UUID.class).toString(),
                resultSet.getString(prefix + "task_id"),
                TaskRunStatus.valueOf(resultSet.getString(prefix + "task_run_status")),
                SuccessorProcessingStatus.valueOf(resultSet.getString(prefix + "successor_processing_status")),
                resultSet.getInt(prefix + "attempt_count"),
                resultSet.getString(prefix + "idempotency_key"),
                resolvedInput,
                output,
                lastFailure,
                resultSet.getString(prefix + "scheduler_id"),
                resultSet.getObject(prefix + "successor_processing_lease_expiration_time", Instant.class),
                resultSet.getObject(prefix + "next_attempt_time", Instant.class),
                resultSet.getObject(prefix + "creation_time", Instant.class),
                resultSet.getObject(prefix + "ready_time", Instant.class),
                resultSet.getObject(prefix + "start_time", Instant.class),
                resultSet.getObject(prefix + "completion_time", Instant.class),
                resultSet.getString(prefix + "cancellation_reason"),
                resultSet.getString(prefix + "skip_reason"),
                resultSet.getLong(prefix + "version")
        );
    }

    private TaskAttemptSnapshot mapTaskAttemptSnapshot(ResultSet resultSet) throws SQLException {
        String outputJsonString = resultSet.getString("output");
        String lastFailureJsonString = resultSet.getString("last_failure");

        Map<String, Object> output;
        TaskFailureJson taskFailureJson;

        try {
            output = objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            taskFailureJson = objectMapper.readValue(lastFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure lastFailure = new TaskFailure(
                taskFailureJson.type,
                taskFailureJson.phase,
                taskFailureJson.retryability,
                taskFailureJson.code,
                taskFailureJson.message,
                taskFailureJson.exceptionType,
                taskFailureJson.details
        );

        return new TaskAttemptSnapshot(
                resultSet.getString("attempt_id"),
                resultSet.getString("workflow_run_id"),
                resultSet.getString("task_id"),
                resultSet.getInt("attempt_number"),
                TaskAttemptStatus.valueOf(resultSet.getString("task_attempt_status")),
                resultSet.getObject("start_time", Instant.class),
                resultSet.getObject("completion_time", Instant.class),
                output,
                lastFailure,
                resultSet.getString("cancellation_reason"),
                resultSet.getString("worker_id"),
                resultSet.getObject("lease_expiration_time", Instant.class),
                resultSet.getLong("version")
        );
    }

    private TaskAttemptSnapshot mapTaskAttemptSnapshot(ResultSet resultSet, String prefix) throws SQLException {
        String outputJsonString = resultSet.getString(prefix + "output");
        String lastFailureJsonString = resultSet.getString(prefix + "last_failure");

        Map<String, Object> output;
        TaskFailureJson taskFailureJson;

        try {
            output = objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            taskFailureJson = objectMapper.readValue(lastFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure lastFailure = new TaskFailure(
                taskFailureJson.type,
                taskFailureJson.phase,
                taskFailureJson.retryability,
                taskFailureJson.code,
                taskFailureJson.message,
                taskFailureJson.exceptionType,
                taskFailureJson.details
        );

        return new TaskAttemptSnapshot(
                resultSet.getString(prefix + "attempt_id"),
                resultSet.getString(prefix + "workflow_run_id"),
                resultSet.getString(prefix + "task_id"),
                resultSet.getInt(prefix + "attempt_number"),
                TaskAttemptStatus.valueOf(resultSet.getString(prefix + "task_attempt_status")),
                resultSet.getObject(prefix + "start_time", Instant.class),
                resultSet.getObject(prefix + "completion_time", Instant.class),
                output,
                lastFailure,
                resultSet.getString(prefix + "cancellation_reason"),
                resultSet.getString(prefix + "worker_id"),
                resultSet.getObject(prefix + "lease_expiration_time", Instant.class),
                resultSet.getLong(prefix + "version")
        );
    }
}