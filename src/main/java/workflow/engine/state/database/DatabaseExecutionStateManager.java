package workflow.engine.state.database;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledTaskCondition;
import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.compilation.value.CompiledValue;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.execution.TaskFailure;
import workflow.engine.execution.TaskSkipType;
import workflow.engine.execution.WorkflowCompletionResult;
import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.policy.RetryPolicy;
import com.fasterxml.jackson.core.type.TypeReference;
import workflow.engine.state.*;
import workflow.engine.state.database.json.*;
import workflow.engine.state.database.json.value.CompiledValueJson;
import workflow.engine.state.database.json.value.ObjectValueJson;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.Dependency;

import javax.sql.DataSource;
import java.sql.*;
import java.time.*;
import java.util.*;

public class DatabaseExecutionStateManager implements ExecutionStateManager {
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final CompiledWorkflowHasher compiledWorkflowHasher;
    private final CompiledValueJsonConverter compiledValueJsonConverter;

    public DatabaseExecutionStateManager(DataSource dataSource, ObjectMapper objectMapper, Clock clock, CompiledWorkflowHasher compiledWorkflowHasher, CompiledValueJsonConverter compiledValueJsonConverter) {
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

        if (compiledValueJsonConverter == null) {
            throw new IllegalArgumentException("Compiled value json converter cannot be null");
        }

        this.dataSource = dataSource;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.compiledWorkflowHasher = compiledWorkflowHasher;
        this.compiledValueJsonConverter = compiledValueJsonConverter;
    }

    @Override
    public CompiledWorkflowSnapshot storeCompiledWorkflow(String workflowId, String workflowName, CompiledWorkflow compiledWorkflow) {
        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (compiledWorkflow == null) {
            throw new IllegalArgumentException("Compiled workflow cannot be null");
        }

        String sql = """
                INSERT INTO compiled_workflows (
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                )
                VALUES (?, ?, ?, ?, ?::jsonb, ?)
                ON CONFLICT (workflow_id, compiled_workflow_hash)
                    DO NOTHING
                RETURNING
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                """;

        Instant creationTime = clock.instant();

        UUID compiledWorkflowId = UUID.randomUUID();
        String compiledWorkflowHash = compiledWorkflowHasher.hash(compiledWorkflow);

        Map<String, CompiledTaskJson> compiledTaskJsons = new LinkedHashMap<>();

        for (Map.Entry<String, CompiledTask> entry : compiledWorkflow.getCompiledTasks().entrySet()) {
            String taskId = entry.getKey();
            CompiledTask compiledTask = entry.getValue();

            TaskType taskType = compiledTask.getType();
            TaskTypeJson taskTypeJson = new TaskTypeJson(taskType.getName(), taskType.getVersion());

            ObjectValue inputRoot = compiledTask.getCompiledTaskInput().getInputRoot();
            ObjectValueJson inputRootJson = (ObjectValueJson) compiledValueJsonConverter.convertToJson(inputRoot);

            CompiledTaskInputJson compiledTaskInputJson = new CompiledTaskInputJson(inputRootJson);

            RetryPolicy retryPolicy = compiledTask.getRetryPolicy();
            RetryPolicyJson retryPolicyJson = new RetryPolicyJson(retryPolicy.getStrategy(), retryPolicy.getMaxAttempts(), retryPolicy.getInitialDelayMs());

            CompiledTaskCondition compiledTaskCondition = compiledTask.getCompiledTaskCondition();
            CompiledTaskConditionJson compiledTaskConditionJson;

            if (compiledTaskCondition == null) {
                compiledTaskConditionJson = null;
            } else {
                CompiledValueJson leftValueJson = compiledValueJsonConverter.convertToJson(compiledTaskCondition.getLeftCompiledValue());
                CompiledValueJson rightValueJson = compiledValueJsonConverter.convertToJson(compiledTaskCondition.getRightCompiledValue());

                compiledTaskConditionJson = new CompiledTaskConditionJson(leftValueJson, compiledTaskCondition.getConditionOperator(), rightValueJson);
            }

            CompiledTaskJson compiledTaskJson = new CompiledTaskJson(taskId, taskTypeJson, compiledTaskInputJson, retryPolicyJson, compiledTaskConditionJson, compiledTask.allowsSkippedPredecessors());

            compiledTaskJsons.put(taskId, compiledTaskJson);
        }

        Set<DependencyJson> dependencyJsons = new LinkedHashSet<>();

        for (Dependency dependency : compiledWorkflow.getDependencies()) {
            DependencyJson dependencyJson = new DependencyJson(dependency.getPrerequisiteTaskId(), dependency.getDependentTaskId());

            dependencyJsons.add(dependencyJson);
        }

        CompiledWorkflowJson compiledWorkflowJson = new CompiledWorkflowJson(
                workflowId,
                compiledTaskJsons,
                dependencyJsons,
                compiledWorkflow.getPredecessors(),
                compiledWorkflow.getSuccessors(),
                compiledWorkflow.getRootTaskIds(),
                compiledWorkflow.getTopologicalOrder()
        );

        String compiledWorkflowJsonString;

        try {
            compiledWorkflowJsonString = objectMapper.writeValueAsString(compiledWorkflowJson);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, compiledWorkflowId);
                statement.setObject(2, workflowId);
                statement.setString(3, workflowName);
                statement.setObject(4, compiledWorkflowHash);
                statement.setString(5, compiledWorkflowJsonString);
                statement.setObject(6, creationTime.atOffset(ZoneOffset.UTC));

                try (ResultSet resultSet = statement.executeQuery()){
                    if (!(resultSet.next())) {
                        connection.rollback();

                        CompiledWorkflowSnapshot compiledWorkflowSnapshot = getCompiledWorkflowSnapshot(workflowId, compiledWorkflowHash, connection);

                        if (compiledWorkflowSnapshot == null) {
                            throw new IllegalStateException("Compiled workflow could not be stored even though its workflowId-hash combination does not exist in the database");
                        }

                        return compiledWorkflowSnapshot;
                    }

                    connection.commit();

                    return mapCompiledWorkflowSnapshot(resultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public CompiledWorkflowSnapshot getCompiledWorkflow(String compiledWorkflowId) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                FROM compiled_workflows
                WHERE compiled_workflow_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(compiledWorkflowId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return null;
                }

                return mapCompiledWorkflowSnapshot(resultSet);
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Map<String, CompiledWorkflowSnapshot> getCompiledWorkflows() {
        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                FROM compiled_workflows
                """;

        try (
                Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()
        ) {
            try (ResultSet resultSet = statement.executeQuery(sql)) {
                Map<String, CompiledWorkflowSnapshot> compiledWorkflows = new LinkedHashMap<>();

                while(resultSet.next()) {
                    String compiledWorkflowId = resultSet.getObject("compiled_workflow_id", UUID.class).toString();
                    CompiledWorkflowSnapshot compiledWorkflow = mapCompiledWorkflowSnapshot(resultSet);

                    compiledWorkflows.put(compiledWorkflowId, compiledWorkflow);
                }

                return compiledWorkflows;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Map<String, CompiledWorkflowSnapshot> getCompiledWorkflowsByWorkflowIds(Set<String> workflowIds) {
        if (workflowIds == null) {
            throw new IllegalArgumentException("Workflow ids set cannot be null");
        }

        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                FROM compiled_workflows
                WHERE workflow_id = ANY(?)
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setArray(1, connection.createArrayOf("text", workflowIds.toArray(new String[0])));

            try (ResultSet resultSet = statement.executeQuery()) {
                Map<String, CompiledWorkflowSnapshot> compiledWorkflowSnapshots = new LinkedHashMap<>();

                while (resultSet.next()) {
                    String compiledWorkflowId = resultSet.getString("compiled_workflow_id");
                    CompiledWorkflowSnapshot compiledWorkflowSnapshot = mapCompiledWorkflowSnapshot(resultSet);

                    compiledWorkflowSnapshots.put(compiledWorkflowId, compiledWorkflowSnapshot);
                }

                return compiledWorkflowSnapshots;
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public CompiledWorkflowSummary getCompiledWorkflowSummary(String compiledWorkflowId) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    creation_time
                FROM compiled_workflows
                WHERE compiled_workflow_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(compiledWorkflowId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return null;
                }

                return mapCompiledWorkflowSummary(resultSet);
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Map<String, CompiledWorkflowSummary> getCompiledWorkflowSummariesByWorkflowIds(Set<String> workflowIds) {
        if (workflowIds == null) {
            throw new IllegalArgumentException("Workflow ids set cannot be null");
        }

        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    creation_time
                FROM compiled_workflows
                WHERE workflow_id = ANY(?)
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setArray(1, connection.createArrayOf("text", workflowIds.toArray(new String[0])));

            try (ResultSet resultSet = statement.executeQuery()) {
                Map<String, CompiledWorkflowSummary> compiledWorkflowSummaries = new LinkedHashMap<>();

                while (resultSet.next()) {
                    String compiledWorkflowId = resultSet.getString("compiled_workflow_id");
                    CompiledWorkflowSummary compiledWorkflowSummary = mapCompiledWorkflowSummary(resultSet);

                    compiledWorkflowSummaries.put(compiledWorkflowId, compiledWorkflowSummary);
                }

                return compiledWorkflowSummaries;
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public Optional<WorkflowRunSnapshot> tryCreateWorkflowRun(String workflowRunId, String compiledWorkflowId, String schedulerId, Duration schedulerLeaseDuration) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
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

        long schedulerLeaseDurationMs = schedulerLeaseDuration.toMillis();

        if (schedulerLeaseDurationMs < 1) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be less than 1 millisecond");
        }

        String workflowSql = """
                INSERT INTO workflow_runs (
                    workflow_run_id,
                    compiled_workflow_id,
                    creation_time,
                    workflow_run_status,
                    scheduler_id,
                    scheduler_lease_expiration_time,
                    scheduler_lease_round,
                    version
                )
                VALUES (?, ?, ?, 'CREATED',
                    ?, clock_timestamp() + (? * INTERVAL '1 millisecond'), 0, 0)
                ON CONFLICT (workflow_run_id) DO NOTHING
                RETURNING
                    workflow_run_id,
                    compiled_workflow_id,
                    workflow_run_status,
                    creation_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    scheduler_id,
                    scheduler_lease_expiration_time,
                    scheduler_lease_round,
                    version
                """;

        String taskSql = """
                INSERT INTO task_runs (
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                )
                VALUES (
                      ?, ?, 'PENDING', 'NOT_REQUIRED', 0, ?,
                     NULL, NULL, NULL, NULL, NULL, NULL,
                     ?, NULL, NULL, NULL, NULL, NULL, NULL, 0
                )
                """;

        Instant creationTime = clock.instant();

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            CompiledWorkflowSnapshot compiledWorkflowSnapshot = getCompiledWorkflowSnapshot(compiledWorkflowId, connection);

            if (compiledWorkflowSnapshot == null) {
                throw new IllegalStateException("Compiled workflow '" + compiledWorkflowId + "' does not exist");
            }

            String workflowId = compiledWorkflowSnapshot.getWorkflowId();

            WorkflowRunSnapshot workflowRunSnapshot;

            try (PreparedStatement workflowStatement = connection.prepareStatement(workflowSql)) {
                workflowStatement.setObject(1, UUID.fromString(workflowRunId));
                workflowStatement.setObject(2, UUID.fromString(compiledWorkflowId));
                workflowStatement.setObject(3, creationTime.atOffset(ZoneOffset.UTC));
                workflowStatement.setString(4, schedulerId);
                workflowStatement.setLong(5, schedulerLeaseDurationMs);

                try (ResultSet workflowResultSet = workflowStatement.executeQuery()){
                    if (!(workflowResultSet.next())) {
                        connection.rollback();

                        return Optional.empty();
                    }

                    workflowRunSnapshot = mapWorkflowRunSnapshot(workflowResultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                Map<String, CompiledTask> compiledTasks = compiledWorkflowSnapshot.getCompiledWorkflow().getCompiledTasks();

                for (Map.Entry<String, CompiledTask> entry : compiledTasks.entrySet()) {
                    String taskId = entry.getKey();

                    if (taskId == null) {
                        throw new IllegalStateException("Workflow '" + workflowId + "' cannot have a null task id");
                    }

                    taskStatement.setObject(1, UUID.fromString(workflowRunId));
                    taskStatement.setString(2, taskId);
                    taskStatement.setString(3, workflowRunId + ":" + taskId);
                    taskStatement.setObject(4, creationTime.atOffset(ZoneOffset.UTC));

                    taskStatement.addBatch();
                }

                int[] taskResults = taskStatement.executeBatch();

                int tasksInserted = taskResults.length;
                int compiledTasksCount = compiledTasks.size();

                if (tasksInserted != compiledTasksCount) {
                    throw new IllegalStorageResultException("Tried to create workflow run with " + compiledTasksCount + " tasks but only " + tasksInserted + " were inserted");
                }

                for (int taskResult : taskResults) {
                    if (taskResult == Statement.EXECUTE_FAILED) {
                        throw new IllegalStorageResultException("Task run insertion during workflow run creation failed");
                    }

                    if (taskResult != 1 && taskResult != Statement.SUCCESS_NO_INFO) {
                        throw new IllegalStorageResultException("Expected 1 task run to be inserted to workflow run '" + workflowRunId + "' per query but '" + taskResult + "' were inserted instead in one query");
                    }
                }

                connection.commit();

                return  Optional.of(workflowRunSnapshot);
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public WorkflowRunSnapshot getWorkflowRun(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT
                    workflow_run_id,
                    compiled_workflow_id,
                    workflow_run_status,
                    creation_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    scheduler_id,
                    scheduler_lease_expiration_time,
                    scheduler_lease_round,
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
    public Map<String, WorkflowRunSnapshot> getWorkflowRuns() {
        String sql = """
                SELECT
                    workflow_run_id,
                    compiled_workflow_id,
                    workflow_run_status,
                    creation_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    scheduler_id,
                    scheduler_lease_expiration_time,
                    scheduler_lease_round,
                    version
                FROM workflow_runs
                """;

        try (
                Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()
        ) {
            try (ResultSet resultSet = statement.executeQuery(sql)) {
                Map<String, WorkflowRunSnapshot> workflowRunSnapshots = new LinkedHashMap<>();

                while (resultSet.next()) {
                    String workflowRunId = resultSet.getObject("workflow_run_id", UUID.class).toString();

                    workflowRunSnapshots.put(workflowRunId, mapWorkflowRunSnapshot(resultSet));
                }

                return workflowRunSnapshots;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Map<String, WorkflowRunSnapshot> getWorkflowRunsByWorkflowIds(Set<String> workflowIds) {
        if (workflowIds == null) {
            throw new IllegalArgumentException("Workflow ids set cannot be null");
        }

        String sql = """
                SELECT
                    wr.workflow_run_id,
                    wr.compiled_workflow_id,
                    wr.workflow_run_status,
                    wr.creation_time,
                    wr.start_time,
                    wr.completion_time,
                    wr.cancellation_reason,
                    wr.scheduler_id,
                    wr.scheduler_lease_expiration_time,
                    wr.scheduler_lease_round,
                    wr.version
                FROM workflow_runs wr
                WHERE EXISTS (
                    SELECT 1
                    FROM compiled_workflows cw
                    WHERE cw.compiled_workflow_id = wr.compiled_workflow_id
                        AND cw.workflow_id = ANY(?)
                )
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setArray(1, connection.createArrayOf("text", workflowIds.toArray(new String[0])));

            try (ResultSet resultSet = statement.executeQuery()) {
                Map<String, WorkflowRunSnapshot> workflowRunSnapshots = new LinkedHashMap<>();

                while (resultSet.next()) {
                    String workflowRunId = resultSet.getString("workflow_run_id");
                    WorkflowRunSnapshot workflowRunSnapshot = mapWorkflowRunSnapshot(resultSet);

                    workflowRunSnapshots.put(workflowRunId, workflowRunSnapshot);
                }

                return workflowRunSnapshots;
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public List<String> getStartedWorkflowRunIds() {
        String sql = """
                SELECT workflow_run_id
                FROM workflow_runs
                WHERE workflow_run_status IN ('CREATED', 'RUNNING')
                """;

        try (
                Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()
        ) {
            try (ResultSet resultSet = statement.executeQuery(sql)) {
                List<String> startedWorkflowRunIds = new ArrayList<>();

                while (resultSet.next()) {
                    String workflowRunId = resultSet.getObject("workflow_run_id", UUID.class).toString();

                    startedWorkflowRunIds.add(workflowRunId);
                }

                return startedWorkflowRunIds;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<WorkflowRunSnapshot> tryStartWorkflowRun(String workflowRunId, Instant startTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (startTime == null) {
            throw new IllegalArgumentException("Workflow run start time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        String workflowSql = """
                UPDATE workflow_runs
                SET
                    workflow_run_status = 'RUNNING',
                    start_time = ?,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND workflow_run_status = 'CREATED'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    compiled_workflow_id,
                    workflow_run_status,
                    creation_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    scheduler_id,
                    scheduler_lease_expiration_time,
                    scheduler_lease_round,
                    version
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement workflowStatement = connection.prepareStatement(workflowSql)
        ) {
            workflowStatement.setObject(1, startTime.atOffset(ZoneOffset.UTC));
            workflowStatement.setObject(2, UUID.fromString(workflowRunId));
            workflowStatement.setLong(3, expectedVersion);

            try (ResultSet workflowResultSet = workflowStatement.executeQuery()) {
                if (!(workflowResultSet.next())) {
                    if (!(workflowRunExists(workflowRunId, connection))) {
                        throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                return Optional.of(mapWorkflowRunSnapshot(workflowResultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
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
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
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
            statement.setObject(1, UUID.fromString(workflowRunId));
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
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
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
                    if (!(workflowRunExists(workflowRunId, connection))) {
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

        String sql = """
                UPDATE task_runs
                SET
                    task_run_status = 'READY',
                    ready_time = ?,
                    next_attempt_time = NULL,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'PENDING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            try {
                WorkflowRunSnapshot workflowRunSnapshot = getWorkflowRunForShare(workflowRunId, connection);

                if (workflowRunSnapshot == null) {
                    throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                }

                WorkflowRunStatus workflowRunStatus = workflowRunSnapshot.getWorkflowRunStatus();

                if (workflowRunStatus != WorkflowRunStatus.RUNNING) {
                    throw new IllegalStateException("Cannot mark task run '" + taskId + "' ready because workflow run '" + workflowRunId + "' is " + workflowRunStatus);
                }

                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setObject(1, readyTime.atOffset(ZoneOffset.UTC));
                    statement.setObject(2, UUID.fromString(workflowRunId));
                    statement.setString(3, taskId);
                    statement.setLong(4, expectedVersion);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (!(resultSet.next())) {
                            connection.rollback();

                            if (!(taskRunExists(workflowRunId, taskId, connection))) {
                                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                            }

                            return Optional.empty();
                        }

                        connection.commit();

                        return Optional.of(mapTaskRunSnapshot(resultSet));
                    }
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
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
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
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
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!(workflowRunExists(workflowRunId, connection))) {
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
    public Optional<TaskRunSnapshot> tryPromoteNextEligibleRetry(String workflowRunId, Instant readyTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (readyTime == null) {
            throw new IllegalArgumentException("Ready time cannot be null");
        }

        String selectSql = """
                SELECT
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND task_run_status = 'RETRY_WAIT'
                ORDER BY next_attempt_time, task_id
                LIMIT 1
                """;

        String updateSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'READY',
                    ready_time = ?,
                    next_attempt_time = NULL,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RETRY_WAIT'
                    AND version = ?
                    AND next_attempt_time <= ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            String taskId;
            long version;
            Instant nextAttemptTime;

            try (PreparedStatement selectStatement = connection.prepareStatement(selectSql)) {
                selectStatement.setObject(1, UUID.fromString(workflowRunId));

                try (ResultSet selectResultSet = selectStatement.executeQuery()) {
                    if (!(selectResultSet.next())) {
                        connection.rollback();

                        if (!(workflowRunExists(workflowRunId, connection))) {
                            throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    taskId = selectResultSet.getString("task_id");
                    version = selectResultSet.getLong("version");
                    nextAttemptTime = selectResultSet.getObject("next_attempt_time", OffsetDateTime.class).toInstant();

                    if (nextAttemptTime == null) {
                        throw new IllegalStateException("Task in RETRY_WAIT has no next attempt time: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                    }

                    if (readyTime.isBefore(nextAttemptTime)) {
                        connection.rollback();

                        return Optional.empty();
                    }
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            try (PreparedStatement updateStatement = connection.prepareStatement(updateSql)) {
                updateStatement.setObject(1, readyTime.atOffset(ZoneOffset.UTC));
                updateStatement.setObject(2, UUID.fromString(workflowRunId));
                updateStatement.setString(3, taskId);
                updateStatement.setLong(4, version);
                updateStatement.setObject(5, nextAttemptTime.atOffset(ZoneOffset.UTC));

                try (ResultSet updateResultSet = updateStatement.executeQuery()) {
                    if (!(updateResultSet.next())) {
                        connection.rollback();

                        // I am going to make this kind of conflict that happens between queries return Optional.empty() because it could be a legitimate conflict
                        return Optional.empty();
                    }

                    connection.commit();

                    return Optional.of(mapTaskRunSnapshot(updateResultSet));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<TaskAttemptSnapshotResult> tryClaimTask(TaskClaimRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Task claim request cannot be null");
        }

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'RUNNING',
                    attempt_count = attempt_count + 1,
                    start_time = COALESCE(start_time, ?),
                    ready_time = NULL,
                    next_attempt_time = NULL,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'READY'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        String attemptSql = """
                INSERT INTO task_attempts (
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    start_time,
                    worker_id,
                    lease_expiration_time,
                    task_attempt_status,
                    version
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, 'RUNNING', 0)
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            String workflowRunId = request.getWorkflowRunId();
            String taskId = request.getTaskId();
            Instant startTime = request.getStartTime();

            // This lock is important
            // It is shared with cancelWorkflow
            // cancelWorkflow is not safe to run if tryClaimTask could also be running
            // because it cancels all attempts before all tasks, so a task cannot add an attempt mid cancellation without risking incomplete cancellation
            WorkflowRunSnapshot workflowRunSnapshot = getWorkflowRunForShare(workflowRunId, connection);

            if (workflowRunSnapshot == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
            }

            WorkflowRunStatus workflowRunStatus = workflowRunSnapshot.getWorkflowRunStatus();

            if (workflowRunStatus != WorkflowRunStatus.RUNNING) {
                throw new IllegalStateException("Cannot claim task run '" + taskId + "' because workflow run '" + workflowRunId + "' is " + workflowRunStatus);
            }

            TaskRunSnapshot taskRunSnapshot;

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setObject(1, startTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(2, UUID.fromString(workflowRunId));
                taskStatement.setString(3, taskId);
                taskStatement.setLong(4, request.getExpectedVersion());

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        if (!(taskRunExists(workflowRunId, taskId, connection))) {
                            throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    taskRunSnapshot = mapTaskRunSnapshot(taskResultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                UUID attemptId = UUID.randomUUID();

                attemptStatement.setObject(1, attemptId);
                attemptStatement.setObject(2, UUID.fromString(workflowRunId));
                attemptStatement.setString(3, taskId);
                attemptStatement.setInt(4, taskRunSnapshot.getAttemptCount());
                attemptStatement.setObject(5, startTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setString(6, request.getWorkerId());
                attemptStatement.setObject(7, request.getLeaseExpirationTime().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        connection.rollback();

                        // I am going to make this kind of conflict that happens between queries return Optional.empty() because it could be a legitimate conflict
                        return Optional.empty();
                    }

                    connection.commit();

                    return Optional.of(new TaskAttemptSnapshotResult(taskRunSnapshot, mapTaskAttemptSnapshot(attemptResultSet)));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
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
                    lease_expiration_time = ?,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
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
                    a.completion_time,
                    a.output,
                    a.task_failure,
                    a.cancellation_reason,
                    a.worker_id,
                    a.lease_expiration_time,
                    a.version
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setObject(1, clock.instant().plus(leaseDuration).atOffset(ZoneOffset.UTC));
            statement.setObject(2, UUID.fromString(attemptId));
            statement.setLong(3, expectedVersion);
            statement.setString(4, workerId);
            statement.setObject(5, clock.instant().atOffset(ZoneOffset.UTC));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    String workflowRunId = resultSet.getObject("workflow_run_id", UUID.class).toString();
                    String taskId = resultSet.getString("task_id");

                    if (!(taskRunExists(workflowRunId, taskId, connection))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    connection.commit();

                    return Optional.of(mapTaskAttemptSnapshot(resultSet));
                } else if (!(taskAttemptExists(attemptId, connection))) {
                    throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                } else {
                    return Optional.empty();
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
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
                    t.failed_execution_count AS t_failed_execution_count,
                    t.lease_recovery_count AS t_lease_recovery_count,
                    t.idempotency_key AS t_idempotency_key,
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
                    t.task_skip_type AS t_task_skip_type,
                    t.cancellation_reason AS t_cancellation_reason,
                    t.skip_reason AS t_skip_reason,
                    t.version AS t_version,
                    a.attempt_id AS a_attempt_id,
                    a.workflow_run_id AS a_workflow_run_id,
                    a.task_id AS a_task_id,
                    a.attempt_number AS a_attempt_number,
                    a.task_attempt_status AS a_task_attempt_status,
                    a.start_time AS a_start_time,
                    a.completion_time AS a_completion_time,
                    a.output AS a_output,
                    a.task_failure AS a_task_failure,
                    a.cancellation_reason AS a_cancellation_reason,
                    a.worker_id AS a_worker_id,
                    a.lease_expiration_time AS a_lease_expiration_time,
                    a.version AS a_version
                FROM 
                    task_attempts a
                    INNER JOIN task_runs t
                        ON a.workflow_run_id = t.workflow_run_id
                        AND a.task_id = t.task_id
                    INNER JOIN workflow_runs w
                        ON w.workflow_run_id = a.workflow_run_id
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
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, clock.instant().atOffset(ZoneOffset.UTC));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!workflowRunExists(workflowRunId, connection)) {
                        throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                return Optional.of(new ExpiredAttemptResult(resultSet.getObject("w_compiled_workflow_id", UUID.class).toString(), mapTaskRunSnapshot(resultSet, "t_"), mapTaskAttemptSnapshot(resultSet, "a_")));
            }


        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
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

        String taskSql = """
                UPDATE task_runs
                SET
                    resolved_input = COALESCE(resolved_input, ?::jsonb),
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        String attemptSql = """
                UPDATE task_attempts
                SET version = version + 1
                WHERE attempt_id = ?
                    AND workflow_run_id = ?
                    AND task_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            TaskAttemptSnapshot taskAttemptSnapshot;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setObject(1, UUID.fromString(attemptId));
                attemptStatement.setObject(2, UUID.fromString(workflowRunId));
                attemptStatement.setString(3, taskId);
                attemptStatement.setLong(4, expectedTaskAttemptVersion);

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        connection.rollback();

                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' in task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                        }

                        TaskAttemptSnapshot failedTaskAttemptSnapshot = getTaskAttempt(attemptId, connection);

                        if (!(failedTaskAttemptSnapshot.getWorkflowRunId().equals(workflowRunId)) || !(failedTaskAttemptSnapshot.getTaskId().equals(taskId))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not belong to task '" + taskId + "' in workflow run '" + workflowRunId + "'");
                        }

                        return Optional.empty();
                    }

                    taskAttemptSnapshot = mapTaskAttemptSnapshot(attemptResultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            if (taskRunSnapshot.getTaskRunStatus() != TaskRunStatus.RUNNING) {
                connection.rollback();

                return Optional.empty();
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            Map<String, Object> taskRunResolvedInput = taskRunSnapshot.getResolvedInput();

            if (taskRunResolvedInput != null && !(taskRunResolvedInput.equals(resolvedInput))) {
                throw new IllegalStateException("Retry attempt resolved input differs from the original resolved input: workflowRunId=" + workflowRunId + "; taskId=" + taskId + "; attemptId=" + attemptId);
            }

            String resolvedInputJsonString;

            try {
                resolvedInputJsonString = objectMapper.writeValueAsString(resolvedInput);
            } catch (JsonProcessingException exception) {
                connection.rollback();

                throw new ExecutionStateStorageException(exception.getMessage(), exception);
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, resolvedInputJsonString);
                taskStatement.setObject(2, UUID.fromString(workflowRunId));
                taskStatement.setString(3, taskId);
                taskStatement.setLong(4, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to record resolved input on task '" + taskId + "' even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(new TaskAttemptSnapshotResult(mapTaskRunSnapshot(taskResultSet), taskAttemptSnapshot));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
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
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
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
            statement.setObject(1, UUID.fromString(attemptId));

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

        String sql = """
                SELECT
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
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
            if (!(taskRunExists(workflowRunId, taskId, connection))) {
                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<TaskAttemptSnapshot> taskAttempts = new ArrayList<>();

                if (!(resultSet.next())) {
                    if (!(taskRunExists(workflowRunId, taskId, connection))) {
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

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'SUCCEEDED',
                    output = ?::jsonb,
                    task_failure = NULL,
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND worker_id = ?
                    AND lease_expiration_time > ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'SUCCEEDED',
                    successor_processing_status = 'PENDING',
                    output = ?::jsonb,
                    last_failure = NULL,
                    next_attempt_time = NULL,
                    completion_time = ?,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            String outputJsonString;

            try {
                outputJsonString = objectMapper.writeValueAsString(output);
            } catch (JsonProcessingException exception) {
                connection.rollback();

                throw new ExecutionStateStorageException(exception.getMessage(), exception);
            }

            String workflowRunId;
            String taskId;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setString(1, outputJsonString);
                attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(3, UUID.fromString(attemptId));
                attemptStatement.setLong(4, expectedTaskAttemptVersion);
                attemptStatement.setString(5, workerId);
                attemptStatement.setObject(6, clock.instant().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot mark attempt succeeded because task '" + taskId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, outputJsonString);
                taskStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(3, UUID.fromString(workflowRunId));
                taskStatement.setString(4, taskId);
                taskStatement.setLong(5, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' SUCCEEDED even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(mapTaskRunSnapshot(taskResultSet));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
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
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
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
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!(workflowRunExists(workflowRunId, connection))) {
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
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
                    cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            try {
                if (!(leaseExpirationTime.isAfter(claimTime))) {
                    throw new IllegalArgumentException("Successor processing lease expiration time must be after the claim time: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

                if (taskRunSnapshot == null) {
                    throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                }

                if (taskRunSnapshot.getVersion() != expectedVersion) {
                    return Optional.empty();
                }

                if (taskRunSnapshot.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PENDING) {
                    return Optional.empty();
                }

                if (taskRunSnapshot.getSchedulerId() != null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PENDING successor processing is already claimed by a scheduler");
                }

                if (taskRunSnapshot.getSuccessorProcessingLeaseExpirationTime() != null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PENDING successor processing already has a lease expiration time");
                }

                if (!(taskRunSnapshot.getTaskRunStatus().isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PENDING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }

            statement.setString(1, schedulerId);
            statement.setObject(2, leaseExpirationTime.atOffset(ZoneOffset.UTC));
            statement.setObject(3, UUID.fromString(workflowRunId));
            statement.setString(4, taskId);
            statement.setLong(5, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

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
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
                    cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            try {
                TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

                if (taskRunSnapshot == null) {
                    throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                }

                if (taskRunSnapshot.getVersion() != expectedVersion) {
                    return Optional.empty();
                }

                if (taskRunSnapshot.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING) {
                    return Optional.empty();
                }

                if (!(taskRunSnapshot.getTaskRunStatus().isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (taskRunSnapshot.getSchedulerId() == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
                }

                Instant successorProcessingLeaseExpirationTime = taskRunSnapshot.getSuccessorProcessingLeaseExpirationTime();

                if (successorProcessingLeaseExpirationTime == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
                }

                if (!(successorProcessingLeaseExpirationTime.isAfter(clock.instant()))) {
                    connection.rollback();

                    return Optional.empty();
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }

            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setString(2, taskId);
            statement.setLong(3, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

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
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
                    cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            try {
                TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

                if (taskRunSnapshot == null) {
                    throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                }

                if (taskRunSnapshot.getVersion() != expectedVersion) {
                    return Optional.empty();
                }

                if (taskRunSnapshot.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING) {
                    return Optional.empty();
                }

                if (!(taskRunSnapshot.getTaskRunStatus().isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                String currentSchedulerId = taskRunSnapshot.getSchedulerId();

                if (currentSchedulerId == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
                }

                if (!(currentSchedulerId.equals(schedulerId))) {
                    connection.rollback();

                    return Optional.empty();
                }

                Instant successorProcessingLeaseExpirationTime = taskRunSnapshot.getSuccessorProcessingLeaseExpirationTime();

                if (successorProcessingLeaseExpirationTime == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
                }

                if (!(successorProcessingLeaseExpirationTime.isAfter(clock.instant()))) {
                    connection.rollback();

                    return Optional.empty();
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }

            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setString(2, taskId);
            statement.setLong(3, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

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
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
                    cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            try {
                TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

                if (taskRunSnapshot == null) {
                    throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                }

                if (taskRunSnapshot.getVersion() != expectedVersion) {
                    return Optional.empty();
                }

                if (taskRunSnapshot.getSuccessorProcessingStatus() != SuccessorProcessingStatus.PROCESSING) {
                    return Optional.empty();
                }

                if (!(taskRunSnapshot.getTaskRunStatus().isTerminal())) {
                    throw new IllegalStateException("Task successor processing status is PROCESSING but task run status is not terminal: workflowRunId=" + workflowRunId + "; taskId=" + taskId);
                }

                if (taskRunSnapshot.getSchedulerId() == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing does not have a scheduler id associated with it");
                }

                Instant successorProcessingLeaseExpirationTime = taskRunSnapshot.getSuccessorProcessingLeaseExpirationTime();

                if (successorProcessingLeaseExpirationTime == null) {
                    throw new IllegalStateException("Task '" + taskId + "' in workflow run '" + workflowRunId + "' with PROCESSING successor processing has a null lease expiration time");
                }

                if (successorProcessingLeaseExpirationTime.isAfter(clock.instant())) {
                    connection.rollback();

                    return Optional.empty();
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }

            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setString(2, taskId);
            statement.setLong(3, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<TaskRunSnapshot> findNextExpiredSuccessorProcessing(String workflowRunId) {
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
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND successor_processing_status = 'PROCESSING'
                    AND successor_processing_lease_expiration_time <= ?
                ORDER BY successor_processing_lease_expiration_time, task_id
                LIMIT 1
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, clock.instant().atOffset(ZoneOffset.UTC));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    if (!(workflowRunExists(workflowRunId, connection))) {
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

        if (expectedTaskRunVersion < 0) {
            throw new IllegalArgumentException("Expected task run version cannot be less than 0");
        }

        if (expectedTaskAttemptVersion < 0) {
            throw new IllegalArgumentException("Expected task attempt version cannot be less than 0");
        }

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'FAILED',
                    task_failure = ?::jsonb,
                    output = NULL,
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND worker_id = ?
                    AND lease_expiration_time > ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'RETRY_WAIT',
                    last_failure = ?::jsonb,
                    output = NULL,
                    next_attempt_time = ?,
                    failed_execution_count = failed_execution_count + 1,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            TaskFailureJson taskFailureJson = new TaskFailureJson(
                    taskFailure.getType(),
                    taskFailure.getPhase(),
                    taskFailure.getRetryability(),
                    taskFailure.getCode(),
                    taskFailure.getMessage(),
                    taskFailure.getExceptionType(),
                    taskFailure.getDetails()
            );

            String taskFailureJsonString;

            try {
                taskFailureJsonString = objectMapper.writeValueAsString(taskFailureJson);
            } catch (JsonProcessingException exception) {
                connection.rollback();

                throw new ExecutionStateStorageException(exception.getMessage(), exception);
            }

            String workflowRunId;
            String taskId;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setString(1, taskFailureJsonString);
                attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(3, UUID.fromString(attemptId));
                attemptStatement.setLong(4, expectedTaskAttemptVersion);
                attemptStatement.setString(5, workerId);
                attemptStatement.setObject(6, clock.instant().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot mark attempt FAILED because task '" + taskId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, taskFailureJsonString);
                taskStatement.setObject(2, nextAttemptTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(3, UUID.fromString(workflowRunId));
                taskStatement.setString(4, taskId);
                taskStatement.setLong(5, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' RETRY_WAIT even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(mapTaskRunSnapshot(taskResultSet));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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
            throw new IllegalArgumentException("Task failure cannot be null or blank");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        String sql = """
        UPDATE task_runs
        SET
            task_run_status = 'FAILED',
            successor_processing_status = 'PENDING',
            last_failure = ?::jsonb,
            output = NULL,
            next_attempt_time = NULL,
            completion_time = ?,
            version = version + 1
        WHERE workflow_run_id = ?
            AND task_id = ?
            AND task_run_status = 'PENDING'
            AND version = ?
        RETURNING 
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
                    cancellation_reason,
            skip_reason,
            version
        """;

        TaskFailureJson taskFailureJson = new TaskFailureJson(taskFailure.getType(), taskFailure.getPhase(), taskFailure.getRetryability(), taskFailure.getCode(), taskFailure.getMessage(), taskFailure.getExceptionType(), taskFailure.getDetails());
        String taskFailureJsonString;

        try {
            taskFailureJsonString = objectMapper.writeValueAsString(taskFailureJson);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, taskFailureJsonString);
            statement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
            statement.setObject(3, UUID.fromString(workflowRunId));
            statement.setString(4, taskId);
            statement.setLong(5, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    if (!(taskRunExists(workflowRunId, taskId, connection))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'ABANDONED',
                    task_failure = ?::jsonb,
                    output = NULL,
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND lease_expiration_time <= ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'RETRY_WAIT',
                    last_failure = ?::jsonb,
                    output = NULL,
                    next_attempt_time = ?,
                    lease_recovery_count = lease_recovery_count + 1,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            TaskFailureJson taskFailureJson = new TaskFailureJson(
                    taskFailure.getType(),
                    taskFailure.getPhase(),
                    taskFailure.getRetryability(),
                    taskFailure.getCode(),
                    taskFailure.getMessage(),
                    taskFailure.getExceptionType(),
                    taskFailure.getDetails()
            );

            String taskFailureJsonString;

            try {
                taskFailureJsonString = objectMapper.writeValueAsString(taskFailureJson);
            } catch (JsonProcessingException exception) {
                connection.rollback();

                throw new ExecutionStateStorageException(exception.getMessage(), exception);
            }

            String workflowRunId;
            String taskId;

            TaskAttemptSnapshot taskAttemptSnapshot;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setString(1, taskFailureJsonString);
                attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(3, UUID.fromString(attemptId));
                attemptStatement.setLong(4, expectedTaskAttemptVersion);
                attemptStatement.setObject(5, clock.instant().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");

                    taskAttemptSnapshot = mapTaskAttemptSnapshot(attemptResultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' ABANDONED because task '" + taskId + "' in workflow run '" + workflowRunId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, taskFailureJsonString);
                taskStatement.setObject(2, nextAttemptTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(3, UUID.fromString(workflowRunId));
                taskStatement.setString(4, taskId);
                taskStatement.setLong(5, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' RETRY_WAIT even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(new TaskAttemptSnapshotResult(mapTaskRunSnapshot(taskResultSet), taskAttemptSnapshot));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'ABANDONED',
                    task_failure = ?::jsonb,
                    output = NULL,
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND lease_expiration_time <= ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'FAILED',
                    successor_processing_status = 'PENDING',
                    last_failure = ?::jsonb,
                    output = NULL,
                    next_attempt_time = NULL,
                    completion_time = ?,
                    lease_recovery_count = lease_recovery_count + 1,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            TaskFailureJson taskFailureJson = new TaskFailureJson(
                    taskFailure.getType(),
                    taskFailure.getPhase(),
                    taskFailure.getRetryability(),
                    taskFailure.getCode(),
                    taskFailure.getMessage(),
                    taskFailure.getExceptionType(),
                    taskFailure.getDetails()
            );

            String taskFailureJsonString;

            try {
                taskFailureJsonString = objectMapper.writeValueAsString(taskFailureJson);
            } catch (JsonProcessingException exception) {
                connection.rollback();

                throw new ExecutionStateStorageException(exception.getMessage(), exception);
            }

            String workflowRunId;
            String taskId;

            TaskAttemptSnapshot taskAttemptSnapshot;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setString(1, taskFailureJsonString);
                attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(3, UUID.fromString(attemptId));
                attemptStatement.setLong(4, expectedTaskAttemptVersion);
                attemptStatement.setObject(5, clock.instant().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");

                    taskAttemptSnapshot = mapTaskAttemptSnapshot(attemptResultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' ABANDONED because task '" + taskId + "' in workflow run '" + workflowRunId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, taskFailureJsonString);
                taskStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(3, UUID.fromString(workflowRunId));
                taskStatement.setString(4, taskId);
                taskStatement.setLong(5, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' FAILED even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(new TaskAttemptSnapshotResult(mapTaskRunSnapshot(taskResultSet), taskAttemptSnapshot));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
        UPDATE task_runs
            SET
                task_run_status = 'SKIPPED',
                successor_processing_status = 'PENDING',
                task_skip_type = ?,
                skip_reason = ?,
                completion_time = ?,
                version = version + 1
        WHERE workflow_run_id = ?
            AND task_id = ?
            AND task_run_status = 'PENDING'
            AND version = ?
        RETURNING 
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
            cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, taskSkipType.toString());
            statement.setString(2, skipReason);
            statement.setObject(3, completionTime.atOffset(ZoneOffset.UTC));
            statement.setObject(4, UUID.fromString(workflowRunId));
            statement.setString(5, taskId);
            statement.setLong(6, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    if (!(taskRunExists(workflowRunId, taskId, connection))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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
            throw new IllegalArgumentException("Task failure cannot be null or blank");
        }

        if (completionTime == null) {
            throw new IllegalArgumentException("Completion time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        String sql = """
        UPDATE task_runs
        SET
            task_run_status = 'FAILED',
            successor_processing_status = 'PENDING',
            cancellation_reason = ?,
            output = NULL,
            next_attempt_time = NULL,
            completion_time = ?,
            version = version + 1
        WHERE workflow_run_id = ?
            AND task_id = ?
            AND task_run_status IN ('PENDING', 'READY')
            AND version = ?
        RETURNING 
            workflow_run_id,
            task_id,
            task_run_status,
            successor_processing_status,
            attempt_count,
            failed_execution_count,
            lease_recovery_count,
            idempotency_key,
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
            task_skip_type,
                    cancellation_reason,
            skip_reason,
            version
        """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            connection.setAutoCommit(false);

            statement.setString(1, cancellationReason);
            statement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
            statement.setObject(3, UUID.fromString(workflowRunId));
            statement.setString(4, taskId);
            statement.setLong(5, expectedVersion);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    connection.rollback();

                    if (!(taskRunExists(workflowRunId, taskId, connection))) {
                        throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
                    }

                    return Optional.empty();
                }

                connection.commit();

                return Optional.of(mapTaskRunSnapshot(resultSet));
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'FAILED',
                    cancellation_reason = ?,
                    output = NULL,
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND worker_id = ?
                    AND lease_expiration_time > ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'CANCELLED',
                    successor_processing_status = 'PENDING',
                    cancellation_reason = ?,
                    output = NULL,
                    next_attempt_time = NULL,
                    completion_time = ?,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            String workflowRunId;
            String taskId;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setString(1, cancellationReason);
                attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(3, UUID.fromString(attemptId));
                attemptStatement.setLong(4, expectedTaskAttemptVersion);
                attemptStatement.setString(5, workerId);
                attemptStatement.setObject(6, clock.instant().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot mark attempt '" + attemptId + "' FAILED because task '" + taskId + "' in workflow run '" + workflowRunId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, cancellationReason);
                taskStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(3, UUID.fromString(workflowRunId));
                taskStatement.setString(4, taskId);
                taskStatement.setLong(5, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' in workflow run '" + workflowRunId + "' CANCELLED even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(mapTaskRunSnapshot(taskResultSet));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public Optional<TaskAttemptSnapshotResult> tryReleaseUndispatchedAttempt(String attemptId, String workerId, Instant completionTime, long expectedTaskRunVersion, long expectedTaskAttemptVersion) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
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

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'ABANDONED',
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    worker_id = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND worker_id = ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = 'READY',
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            String workflowRunId;
            String taskId;

            TaskAttemptSnapshot taskAttemptSnapshot;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setObject(1, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(2, UUID.fromString(attemptId));
                attemptStatement.setLong(3, expectedTaskAttemptVersion);
                attemptStatement.setString(4, workerId);

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");

                    taskAttemptSnapshot = mapTaskAttemptSnapshot(attemptResultSet);
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot release undispatched attempt '" + attemptId + "' because task '" + taskId + "' in workflow run '" + workflowRunId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setObject(1, UUID.fromString(workflowRunId));
                taskStatement.setString(2, taskId);
                taskStatement.setLong(3, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' READY even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(new TaskAttemptSnapshotResult(mapTaskRunSnapshot(taskResultSet), taskAttemptSnapshot));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String taskSql = """
                SELECT
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    cancellation_reason
                FROM task_runs
                WHERE workflow_run_id = ?;
                """;

        String workflowSql = """
                UPDATE workflow_runs
                SET
                    workflow_run_status = ?,
                    completion_time = ?,
                    cancellation_reason = ?,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND workflow_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    compiled_workflow_id,
                    workflow_run_status,
                    creation_time,
                    start_time,
                    completion_time,
                    cancellation_reason,
                    scheduler_id,
                    scheduler_lease_expiration_time,
                    scheduler_lease_round,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            // I get it here even though I could do it in the update later just because I am going to do so much work between now and then
            // It also locks the workflow run and prevents cancelWorkflow from competing with it
            WorkflowRunSnapshot workflowRunSnapshot = getWorkflowRunForUpdate(workflowRunId, connection);

            if (workflowRunSnapshot == null) {
                throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
            }

            if (workflowRunSnapshot.getVersion() != expectedVersion) {
                connection.rollback();

                return WorkflowCompletionResult.conflict();
            }

            if (workflowRunSnapshot.getWorkflowRunStatus() != WorkflowRunStatus.RUNNING) {
                connection.rollback();

                return WorkflowCompletionResult.conflict();
            }

            boolean anyRequiresAttention = false;
            boolean anyFailed = false;
            boolean anyCancelled = false;
            String cancellationReason = null;

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setObject(1, UUID.fromString(workflowRunId));

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    while (taskResultSet.next()) {
                        TaskRunStatus status = TaskRunStatus.valueOf(taskResultSet.getString("task_run_status"));

                        switch (status) {
                            case PENDING, READY, RUNNING, RETRY_WAIT:
                                connection.rollback();
                                return WorkflowCompletionResult.notReady(workflowRunSnapshot);
                            case REQUIRES_ATTENTION:
                                anyRequiresAttention = true;
                                break;
                            case FAILED:
                                anyFailed = true;
                                break;
                            case CANCELLED:
                                anyCancelled = true;
                                cancellationReason = taskResultSet.getString("cancellation_reason");
                                break;
                            case SUCCEEDED, SKIPPED:
                                break;
                        }

                        SuccessorProcessingStatus successorStatus = SuccessorProcessingStatus.valueOf(taskResultSet.getString("successor_processing_status"));

                        if (successorStatus == SuccessorProcessingStatus.PENDING || successorStatus == SuccessorProcessingStatus.PROCESSING) {
                            connection.rollback();

                            return WorkflowCompletionResult.notReady(workflowRunSnapshot);
                        }
                    }
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            WorkflowRunStatus terminalStatus;

            if (anyRequiresAttention) {
                terminalStatus = WorkflowRunStatus.REQUIRES_ATTENTION;
            } else if (anyFailed) {
                terminalStatus = WorkflowRunStatus.FAILED;
            } else if (anyCancelled) {
                terminalStatus = WorkflowRunStatus.CANCELLED;
            } else {
                terminalStatus = WorkflowRunStatus.SUCCEEDED;
            }

            try (PreparedStatement workflowStatement = connection.prepareStatement(workflowSql)) {
                workflowStatement.setString(1, terminalStatus.toString());
                workflowStatement.setObject(2, currentTime.atOffset(ZoneOffset.UTC));
                workflowStatement.setString(3, cancellationReason);
                workflowStatement.setObject(4, UUID.fromString(workflowRunId));
                workflowStatement.setLong(5, expectedVersion);

                try (ResultSet workflowResultSet = workflowStatement.executeQuery()) {
                    if (!(workflowResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to update workflow run '" + workflowRunId + "' even though it was verified and locked");
                    }

                    connection.commit();

                    return WorkflowCompletionResult.completed(mapWorkflowRunSnapshot(workflowResultSet));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String attemptSql = """
            UPDATE task_attempts
            SET
                task_attempt_status = 'FAILED',
                cancellation_reason = ?,
                completion_time = ?,
                lease_expiration_time = NULL,
                version = version + 1
            WHERE workflow_run_id = ?
                AND task_attempt_status = 'RUNNING'
            """;

        String taskSql = """
            UPDATE task_runs
            SET
                task_run_status = 'CANCELLED',
                successor_processing_status = 'PENDING',
                cancellation_reason = ?,
                completion_time = ?,
                next_attempt_time = NULL,
                version = version + 1
            WHERE workflow_run_id = ?
                AND task_run_status IN (
                    'PENDING',
                    'READY',
                    'RUNNING',
                    'RETRY_WAIT'
                )
            """;

        String workflowSql = """
            UPDATE workflow_runs
            SET
                workflow_run_status = 'CANCELLED',
                cancellation_reason = ?,
                completion_time = ?,
                version = version + 1
            WHERE workflow_run_id = ?
            RETURNING
                workflow_run_id,
                compiled_workflow_id,
                workflow_run_status,
                creation_time,
                start_time,
                completion_time,
                cancellation_reason,
                scheduler_id,
                scheduler_lease_expiration_time,
                scheduler_lease_round,
                version
            """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // I get it here even though I could do it in the update later just because I am going to do so much work between now and then.
                // It also locks the workflow and prevents tryClaimTask and tryCompleteWorkflow from competing with it.
                // If tryClaimTask could claim another task, then tasks would have to be done before attempts,
                // but that is generally not preferable because other methods do attempts first and then tasks, and I don't want to introduce any problems where locks cause the program to stall.
                WorkflowRunSnapshot workflowRunSnapshot = getWorkflowRunForUpdate(workflowRunId, connection);

                if (workflowRunSnapshot == null) {
                    throw new IllegalStateException("Workflow run '" + workflowRunId + "' does not exist");
                }

                WorkflowRunStatus workflowRunStatus = workflowRunSnapshot.getWorkflowRunStatus();

                if (workflowRunStatus.isTerminal()) {
                    throw new IllegalStateException("Cannot change workflow run '" + workflowRunId + "' from " + workflowRunStatus + " to CANCELLED");
                }

                try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                    attemptStatement.setString(1, cancellationReason);
                    attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                    attemptStatement.setObject(3, UUID.fromString(workflowRunId));

                    attemptStatement.executeUpdate();
                }

                try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                    taskStatement.setString(1, cancellationReason);
                    taskStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                    taskStatement.setObject(3, UUID.fromString(workflowRunId));

                    taskStatement.executeUpdate();
                }

                try (PreparedStatement workflowStatement = connection.prepareStatement(workflowSql)) {
                    workflowStatement.setString(1, cancellationReason);
                    workflowStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                    workflowStatement.setObject(3, UUID.fromString(workflowRunId));

                    try (ResultSet workflowResultSet = workflowStatement.executeQuery()) {
                        if (!(workflowResultSet.next())) {
                            connection.rollback();

                            throw new IllegalStateException("Failed to cancel workflow run '" + workflowRunId + "' even though it was verified and locked");
                        }

                        connection.commit();

                        return mapWorkflowRunSnapshot(workflowResultSet);
                    }
                }
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    @Override
    public List<Instant> getWorkflowWakeUpTimes(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        String sql = """
                SELECT next_attempt_time AS wake_up_time
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND task_run_status = 'RETRY_WAIT'
                
                UNION
                
                SELECT lease_expiration_time AS wake_up_time
                FROM task_attempts
                WHERE workflow_run_id = ?
                    AND task_attempt_status = 'RUNNING'
                
                UNION
                
                SELECT successor_processing_lease_expiration_time AS wake_up_time
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND successor_processing_status = 'PROCESSING'
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, UUID.fromString(workflowRunId));
            statement.setObject(3, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                List<Instant> workflowWakeUpTimes = new ArrayList<>();

                while (resultSet.next()) {
                    Instant wakeUpTime = resultSet.getObject("wake_up_time", OffsetDateTime.class).toInstant();

                    workflowWakeUpTimes.add(wakeUpTime);
                }

                return workflowWakeUpTimes;
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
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

        String sql = """
                UPDATE workflow_runs
                SET scheduler_lease_expiration_time = clock_timestamp() + (? * INTERVAL '1 millisecond')
                WHERE scheduler_id = ?
                    AND scheduler_lease_expiration_time > clock_timestamp()
                    AND workflow_run_status IN ('CREATED', 'RUNNING')
                RETURNING
                    workflow_run_id
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setLong(1, schedulerLeaseDurationMs);
            statement.setString(2, schedulerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                Set<String> renewedWorkflowRunIds = new HashSet<>();

                while (resultSet.next()) {
                    String workflowRunId = resultSet.getString("workflow_run_id");
                    renewedWorkflowRunIds.add(workflowRunId);
                }

                return renewedWorkflowRunIds;
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public List<String> getLeasedWorkflowRunIds(String schedulerId) {
        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        String sql = """
                SELECT workflow_run_id
                FROM workflow_runs
                WHERE scheduler_id = ?
                    AND scheduler_lease_expiration_time > clock_timestamp()
                    AND workflow_run_status IN ('CREATED', 'RUNNING')
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, schedulerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<String> leasedWorkflowRunIds = new ArrayList<>();

                while (resultSet.next()) {
                    String workflowRunId = resultSet.getString("workflow_run_id");
                    leasedWorkflowRunIds.add(workflowRunId);
                }

                return leasedWorkflowRunIds;
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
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

        String sql = """
                WITH candidates AS (
                    SELECT workflow_run_id
                    FROM workflow_runs
                    WHERE (scheduler_lease_expiration_time IS NULL OR scheduler_lease_expiration_time <= clock_timestamp())
                        AND workflow_run_status IN ('CREATED', 'RUNNING')
                    ORDER BY scheduler_lease_expiration_time NULLS FIRST, workflow_run_id
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE workflow_runs wr
                SET
                    scheduler_id = ?,
                    scheduler_lease_expiration_time = clock_timestamp() + (? * INTERVAL '1 millisecond'),
                    scheduler_lease_round = wr.scheduler_lease_round + 1
                FROM candidates
                WHERE wr.workflow_run_id = candidates.workflow_run_id
                RETURNING
                    wr.workflow_run_id
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setInt(1, limit);
            statement.setString(2, schedulerId);
            statement.setLong(3, schedulerLeaseDurationMs);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<String> claimedWorkflowRunIds = new ArrayList<>();

                while (resultSet.next()) {
                    String workflowRunId = resultSet.getString("workflow_run_id");
                    claimedWorkflowRunIds.add(workflowRunId);
                }

                return claimedWorkflowRunIds;
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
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

        String sql = """
                SELECT 1
                FROM workflow_runs
                WHERE workflow_run_id = ?
                    AND scheduler_id = ?
                    AND scheduler_lease_expiration_time > clock_timestamp()
                    AND workflow_run_status IN ('CREATED', 'RUNNING')
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setString(2, schedulerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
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

        String attemptSql = """
                UPDATE task_attempts
                SET 
                    task_attempt_status = 'FAILED',
                    task_failure = ?::jsonb,
                    output = NULL,
                    completion_time = ?,
                    lease_expiration_time = NULL,
                    version = version + 1
                WHERE attempt_id = ?
                    AND task_attempt_status = 'RUNNING'
                    AND version = ?
                    AND worker_id = ?
                    AND lease_expiration_time > ?
                RETURNING
                    attempt_id,
                    workflow_run_id,
                    task_id,
                    attempt_number,
                    task_attempt_status,
                    start_time,
                    completion_time,
                    output,
                    task_failure,
                    cancellation_reason,
                    worker_id,
                    lease_expiration_time,
                    version
                """;

        String taskSql = """
                UPDATE task_runs
                SET
                    task_run_status = ?,
                    successor_processing_status = 'PENDING',
                    last_failure = ?::jsonb,
                    output = NULL,
                    next_attempt_time = NULL,
                    completion_time = ?,
                    failed_execution_count = failed_execution_count + 1,
                    version = version + 1
                WHERE workflow_run_id = ?
                    AND task_id = ?
                    AND task_run_status = 'RUNNING'
                    AND version = ?
                RETURNING
                    workflow_run_id,
                    task_id,
                    task_run_status,
                    successor_processing_status,
                    attempt_count,
                    failed_execution_count,
                    lease_recovery_count,
                    idempotency_key,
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
                    task_skip_type,
                    cancellation_reason,
                    skip_reason,
                    version
                """;

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);

            TaskFailureJson taskFailureJson = new TaskFailureJson(
                    taskFailure.getType(),
                    taskFailure.getPhase(),
                    taskFailure.getRetryability(),
                    taskFailure.getCode(),
                    taskFailure.getMessage(),
                    taskFailure.getExceptionType(),
                    taskFailure.getDetails()
            );

            String taskFailureJsonString;

            try {
                taskFailureJsonString = objectMapper.writeValueAsString(taskFailureJson);
            } catch (JsonProcessingException exception) {
                connection.rollback();

                throw new ExecutionStateStorageException(exception.getMessage(), exception);
            }

            String workflowRunId;
            String taskId;

            try (PreparedStatement attemptStatement = connection.prepareStatement(attemptSql)) {
                attemptStatement.setString(1, taskFailureJsonString);
                attemptStatement.setObject(2, completionTime.atOffset(ZoneOffset.UTC));
                attemptStatement.setObject(3, UUID.fromString(attemptId));
                attemptStatement.setLong(4, expectedTaskAttemptVersion);
                attemptStatement.setString(5, workerId);
                attemptStatement.setObject(6, clock.instant().atOffset(ZoneOffset.UTC));

                try (ResultSet attemptResultSet = attemptStatement.executeQuery()) {
                    if (!(attemptResultSet.next())) {
                        if (!(taskAttemptExists(attemptId, connection))) {
                            throw new IllegalStateException("Task attempt '" + attemptId + "' does not exist");
                        }

                        return Optional.empty();
                    }

                    workflowRunId = attemptResultSet.getObject("workflow_run_id", UUID.class).toString();
                    taskId = attemptResultSet.getString("task_id");
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }

            TaskRunSnapshot taskRunSnapshot = getTaskRunForUpdate(workflowRunId, taskId, connection);

            if (taskRunSnapshot == null) {
                connection.rollback();

                throw new IllegalStateException("Task run '" + taskId + "' in workflow run '" + workflowRunId + "' does not exist");
            }

            TaskRunStatus taskRunStatus = taskRunSnapshot.getTaskRunStatus();

            if (taskRunStatus != TaskRunStatus.RUNNING) {
                connection.rollback();

                throw new IllegalStateException("Cannot mark attempt FAILED because task '" + taskId + "' is " + taskRunStatus);
            }

            if (taskRunSnapshot.getVersion() != expectedTaskRunVersion) {
                connection.rollback();

                return Optional.empty();
            }

            try (PreparedStatement taskStatement = connection.prepareStatement(taskSql)) {
                taskStatement.setString(1, terminalTaskStatus.toString());
                taskStatement.setString(2, taskFailureJsonString);
                taskStatement.setObject(3, completionTime.atOffset(ZoneOffset.UTC));
                taskStatement.setObject(4, UUID.fromString(workflowRunId));
                taskStatement.setString(5, taskId);
                taskStatement.setLong(6, expectedTaskRunVersion);

                try (ResultSet taskResultSet = taskStatement.executeQuery()) {
                    if (!(taskResultSet.next())) {
                        connection.rollback();

                        throw new IllegalStateException("Failed to mark task '" + taskId + "' " + terminalTaskStatus + " even though its existence was verified");
                    }

                    connection.commit();

                    return Optional.of(mapTaskRunSnapshot(taskResultSet));
                } catch (Exception exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }

                    throw exception;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private CompiledWorkflowSnapshot getCompiledWorkflowSnapshot(String compiledWorkflowId, Connection connection) {
        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                FROM compiled_workflows
                WHERE compiled_workflow_id = ?
                LIMIT 1
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(compiledWorkflowId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapCompiledWorkflowSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private CompiledWorkflowSnapshot getCompiledWorkflowSnapshot(String workflowId, String compiledWorkflowHash, Connection connection) {
        String sql = """
                SELECT
                    compiled_workflow_id,
                    workflow_id,
                    workflow_name,
                    compiled_workflow_hash,
                    compiled_workflow,
                    creation_time
                FROM compiled_workflows
                WHERE workflow_id = ?
                    AND compiled_workflow_hash = ?
                LIMIT 1
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, workflowId);
            statement.setString(2, compiledWorkflowHash);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapCompiledWorkflowSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private WorkflowRunSnapshot getWorkflowRunForUpdate(String workflowRunId, Connection connection) {
        String sql = """
            SELECT
                workflow_run_id,
                compiled_workflow_id,
                workflow_run_status,
                creation_time,
                start_time,
                completion_time,
                cancellation_reason,
                scheduler_id,
                scheduler_lease_expiration_time,
                scheduler_lease_round,
                version
            FROM workflow_runs
            WHERE workflow_run_id = ?
            FOR UPDATE
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapWorkflowRunSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private WorkflowRunSnapshot getWorkflowRunForShare(String workflowRunId, Connection connection) {
        String sql = """
            SELECT
                workflow_run_id,
                compiled_workflow_id,
                workflow_run_status,
                creation_time,
                start_time,
                completion_time,
                cancellation_reason,
                scheduler_id,
                scheduler_lease_expiration_time,
                scheduler_lease_round,
                version
            FROM workflow_runs
            WHERE workflow_run_id = ?
            FOR SHARE
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapWorkflowRunSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private TaskRunSnapshot getTaskRunForUpdate(String workflowRunId, String taskId, Connection connection) {
        String sql = """
            SELECT
                workflow_run_id,
                task_id,
                task_run_status,
                successor_processing_status,
                attempt_count,
                failed_execution_count,
                lease_recovery_count,
                idempotency_key,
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
                task_skip_type,
                    cancellation_reason,
                skip_reason,
                version
            FROM task_runs
            WHERE workflow_run_id = ?
                AND task_id = ?
            FOR UPDATE
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setString(2, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapTaskRunSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private TaskAttemptSnapshot getTaskAttemptForUpdate(String attemptId, Connection connection) {
        String sql = """
            SELECT
                attempt_id,
                workflow_run_id,
                task_id,
                attempt_number,
                task_attempt_status,
                start_time,
                completion_time,
                output,
                task_failure,
                cancellation_reason,
                worker_id,
                lease_expiration_time,
                version
            FROM task_attempts
            WHERE attempt_id = ?
            FOR UPDATE
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(attemptId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapTaskAttemptSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private TaskAttemptSnapshot getTaskAttempt(String attemptId, Connection connection) {
        String sql = """
            SELECT
                attempt_id,
                workflow_run_id,
                task_id,
                attempt_number,
                task_attempt_status,
                start_time,
                completion_time,
                output,
                task_failure,
                cancellation_reason,
                worker_id,
                lease_expiration_time,
                version
            FROM task_attempts
            WHERE attempt_id = ?
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(attemptId));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapTaskAttemptSnapshot(resultSet);
                } else {
                    return null;
                }
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean compiledWorkflowExists(String compiledWorkflowId, Connection connection) {
        String sql = """
                SELECT 1
                FROM compiled_workflows
                WHERE compiled_workflow_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(compiledWorkflowId));

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean workflowRunExists(String workflowRunId, Connection connection) {
        String sql = """
                SELECT 1
                FROM workflow_runs
                WHERE workflow_run_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(workflowRunId));

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean taskRunExists(String workflowRunId, String taskId, Connection connection) {
        String sql = """
                SELECT 1
                FROM task_runs
                WHERE workflow_run_id = ?
                    AND task_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(workflowRunId));
            statement.setObject(2, taskId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private boolean taskAttemptExists(String attemptId, Connection connection) {
        String sql = """
                SELECT 1
                FROM task_attempts
                WHERE attempt_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(attemptId));

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }
    }

    private CompiledWorkflowSnapshot mapCompiledWorkflowSnapshot(ResultSet resultSet) throws SQLException {
        String compiledWorkflowJsonString = resultSet.getString("compiled_workflow");
        CompiledWorkflowJson compiledWorkflowJson;

        try {
            compiledWorkflowJson = objectMapper.readValue(compiledWorkflowJsonString, CompiledWorkflowJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        String workflowId = compiledWorkflowJson.id;

        Map<String, CompiledTaskJson> compiledTaskJsons = compiledWorkflowJson.compiledTaskJsons;

        if (compiledTaskJsons == null) {
            throw new IllegalStateException("Compiled task jsons cannot be null: workflowId=" + workflowId);
        }

        Map<String, CompiledTask> compiledTasks = new LinkedHashMap<>();

        for (Map.Entry<String, CompiledTaskJson> entry : compiledTaskJsons.entrySet()) {
            String taskId = entry.getKey();
            CompiledTaskJson compiledTaskJson = entry.getValue();

            if (compiledTaskJson == null) {
                throw new IllegalStateException("Compiled task json cannot be null: taskId=" + taskId);
            }

            CompiledTaskInputJson compiledTaskInputJson = compiledTaskJson.compiledTaskInputJson;

            if (compiledTaskInputJson == null) {
                throw new IllegalStateException("Compiled task input json cannot be null: taskId=" + taskId);
            }

            CompiledValueJson inputRootJson = compiledTaskInputJson.inputRootJson;

            if (inputRootJson == null) {
                throw new IllegalStateException("Input root json cannot be null: taskId=" + taskId);
            }

            ObjectValue inputRoot = (ObjectValue) compiledValueJsonConverter.convertFromJson(inputRootJson);
            CompiledTaskInput compiledTaskInput = new CompiledTaskInput(inputRoot);

            RetryPolicyJson retryPolicyJson = compiledTaskJson.retryPolicyJson;
            RetryPolicy retryPolicy;

            if (retryPolicyJson == null) {
               retryPolicy = RetryPolicy.none();
            } else {
                retryPolicy = new RetryPolicy(retryPolicyJson.strategy, retryPolicyJson.maxAttempts, retryPolicyJson.initialDelayMs);
            }

            TaskTypeJson taskTypeJson = compiledTaskJson.taskTypeJson;

            if (taskTypeJson == null) {
                throw new IllegalStateException("Task type json cannot be null: taskId=" + taskId);
            }

            TaskType taskType = new TaskType(taskTypeJson.name, taskTypeJson.version);

            CompiledTaskConditionJson compiledTaskConditionJson = compiledTaskJson.compiledTaskConditionJson;
            CompiledTaskCondition compiledTaskCondition;

            if (compiledTaskConditionJson == null) {
                compiledTaskCondition = null;
            } else {
                CompiledValue leftValue = compiledValueJsonConverter.convertFromJson(compiledTaskConditionJson.leftValue);
                CompiledValue rightValue = compiledValueJsonConverter.convertFromJson(compiledTaskConditionJson.rightValue);

                compiledTaskCondition = new CompiledTaskCondition(leftValue, compiledTaskConditionJson.conditionOperator, rightValue);
            }

            compiledTasks.put(
                    taskId,
                    new CompiledTask(
                            taskId,
                            taskType,
                            compiledTaskInput,
                            retryPolicy,
                            compiledTaskCondition,
                            compiledTaskJson.allowSkippedPredecessors
                    )
            );
        }

        Set<DependencyJson> dependencyJsons = compiledWorkflowJson.dependencyJsons;

        if (dependencyJsons == null) {
            throw new IllegalStateException("Dependency jsons set cannot be null: workflowId=" + workflowId);
        }

        Set<Dependency> dependencies = new LinkedHashSet<>();

        for (DependencyJson dependencyJson : compiledWorkflowJson.dependencyJsons) {
            Dependency dependency = new Dependency(dependencyJson.prerequisiteTaskId, dependencyJson.dependentTaskId);

            dependencies.add(dependency);
        }

        Map<String, Set<String>> predecessors = compiledWorkflowJson.predecessors;

        if (predecessors == null) {
            throw new IllegalStateException("Predecessors set cannot be null: workflowId=" + workflowId);
        }

        Map<String, Set<String>> successors = compiledWorkflowJson.successors;

        if (successors == null) {
            throw new IllegalStateException("Successors set cannot be null: workflowId=" + workflowId);
        }

        Set<String> rootTaskIds = compiledWorkflowJson.rootTaskIds;

        if (rootTaskIds == null) {
            throw new IllegalStateException("Root task ids set cannot be null: workflowId=" + workflowId);
        }

        List<String> topologicalOrder = compiledWorkflowJson.topologicalOrder;

        if (topologicalOrder == null) {
            throw new IllegalStateException("Topological order cannot be null: workflowId=" + workflowId);
        }

        CompiledWorkflow compiledWorkflow = new CompiledWorkflow(
                workflowId,
                compiledTasks,
                dependencies,
                predecessors,
                successors,
                rootTaskIds,
                topologicalOrder
        );

        return new CompiledWorkflowSnapshot(
                resultSet.getObject("compiled_workflow_id", UUID.class).toString(),
                resultSet.getString("workflow_id"),
                resultSet.getString("workflow_name"),
                resultSet.getString("compiled_workflow_hash"),
                compiledWorkflow,
                resultSet.getObject("creation_time", OffsetDateTime.class).toInstant()
        );
    }

    private CompiledWorkflowSummary mapCompiledWorkflowSummary(ResultSet resultSet) {
        try {
            return new CompiledWorkflowSummary(
                    resultSet.getString("compiled_workflow_id"),
                    resultSet.getString("workflow_id"),
                    resultSet.getString("workflow_name"),
                    resultSet.getObject("creation_time", OffsetDateTime.class).toInstant()
            );
        } catch (SQLException sqlException) {
            throw new ExecutionStateStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private WorkflowRunSnapshot mapWorkflowRunSnapshot(ResultSet resultSet) throws SQLException {
        OffsetDateTime startTimeOffsetDateTime = resultSet.getObject("start_time", OffsetDateTime.class);
        OffsetDateTime completionTimeOffsetDateTime = resultSet.getObject("completion_time", OffsetDateTime.class);
        OffsetDateTime schedulerLeaseExpirationTimeOffsetDateTime = resultSet.getObject("scheduler_lease_expiration_time", OffsetDateTime.class);

        Instant startTime = startTimeOffsetDateTime == null ? null : startTimeOffsetDateTime.toInstant();
        Instant completionTime = completionTimeOffsetDateTime == null ? null : completionTimeOffsetDateTime.toInstant();
        Instant schedulerLeaseExpirationTime = schedulerLeaseExpirationTimeOffsetDateTime == null ? null : schedulerLeaseExpirationTimeOffsetDateTime.toInstant();

        return new WorkflowRunSnapshot(
                resultSet.getObject("workflow_run_id", UUID.class).toString(),
                resultSet.getObject("compiled_workflow_id", UUID.class).toString(),
                WorkflowRunStatus.valueOf(resultSet.getString("workflow_run_status")),
                resultSet.getObject("creation_time", OffsetDateTime.class).toInstant(),
                startTime,
                completionTime,
                resultSet.getString("cancellation_reason"),
                resultSet.getString("scheduler_id"),
                schedulerLeaseExpirationTime,
                resultSet.getLong("scheduler_lease_round"),
                resultSet.getLong("version")
        );
    }

    private WorkflowRunSnapshot mapWorkflowRunSnapshot(ResultSet resultSet, String prefix) throws SQLException {
        OffsetDateTime startTimeOffsetDateTime = resultSet.getObject(prefix + "start_time", OffsetDateTime.class);
        OffsetDateTime completionTimeOffsetDateTime = resultSet.getObject(prefix + "completion_time", OffsetDateTime.class);
        OffsetDateTime schedulerLeaseExpirationTimeOffsetDateTime = resultSet.getObject(prefix + "scheduler_lease_expiration_time", OffsetDateTime.class);

        Instant startTime = startTimeOffsetDateTime == null ? null : startTimeOffsetDateTime.toInstant();
        Instant completionTime = completionTimeOffsetDateTime == null ? null : completionTimeOffsetDateTime.toInstant();
        Instant schedulerLeaseExpirationTime = schedulerLeaseExpirationTimeOffsetDateTime == null ? null : schedulerLeaseExpirationTimeOffsetDateTime.toInstant();

        return new WorkflowRunSnapshot(
                resultSet.getObject(prefix + "workflow_run_id", UUID.class).toString(),
                resultSet.getObject(prefix + "compiled_workflow_id", UUID.class).toString(),
                WorkflowRunStatus.valueOf(resultSet.getString(prefix + "workflow_run_status")),
                resultSet.getObject(prefix + "creation_time", OffsetDateTime.class).toInstant(),
                startTime,
                completionTime,
                resultSet.getString(prefix + "cancellation_reason"),
                resultSet.getString(prefix + "scheduler_id"),
                schedulerLeaseExpirationTime,
                resultSet.getLong(prefix + "scheduler_lease_round"),
                resultSet.getLong(prefix + "version")
        );
    }

    private TaskRunSnapshot mapTaskRunSnapshot(ResultSet resultSet) throws SQLException {
        String resolvedInputJsonString = resultSet.getString("resolved_input");
        String outputJsonString = resultSet.getString("output");
        String lastFailureJsonString = resultSet.getString("last_failure");

        Map<String, Object> resolvedInput;
        Map<String, Object> output;
        TaskFailureJson lastFailureJson;

        try {

            resolvedInput = resolvedInputJsonString == null ? null : objectMapper.readValue(resolvedInputJsonString, new TypeReference<Map<String, Object>>() {});
            output = outputJsonString == null ? null : objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            lastFailureJson = lastFailureJsonString == null ? null : objectMapper.readValue(lastFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure lastFailure;

        if (lastFailureJson != null) {
            lastFailure = new TaskFailure(
                    lastFailureJson.type,
                    lastFailureJson.phase,
                    lastFailureJson.retryability,
                    lastFailureJson.code,
                    lastFailureJson.message,
                    lastFailureJson.exception_type,
                    lastFailureJson.details
            );
        } else {
            lastFailure = null;
        }

        String taskSkipTypeString = resultSet.getString("task_skip_type");
        TaskSkipType taskSkipType = taskSkipTypeString == null ? null : TaskSkipType.valueOf(taskSkipTypeString);

        OffsetDateTime successorProcessingLeaseExpirationTimeOffsetDateTime = resultSet.getObject("successor_processing_lease_expiration_time", OffsetDateTime.class);
        OffsetDateTime nextAttemptTimeOffsetDateTime = resultSet.getObject("next_attempt_time", OffsetDateTime.class);
        OffsetDateTime readyTimeOffsetDateTime = resultSet.getObject("ready_time", OffsetDateTime.class);
        OffsetDateTime startTimeOffsetDateTime = resultSet.getObject("start_time", OffsetDateTime.class);
        OffsetDateTime completionTimeOffsetDateTime = resultSet.getObject("completion_time", OffsetDateTime.class);

        Instant successorProcessingLeaseExpirationTime = successorProcessingLeaseExpirationTimeOffsetDateTime == null ? null : successorProcessingLeaseExpirationTimeOffsetDateTime.toInstant();
        Instant nextAttemptTime = nextAttemptTimeOffsetDateTime == null ? null : nextAttemptTimeOffsetDateTime.toInstant();
        Instant readyTime = readyTimeOffsetDateTime == null ? null : readyTimeOffsetDateTime.toInstant();
        Instant startTime = startTimeOffsetDateTime == null ? null : startTimeOffsetDateTime.toInstant();
        Instant completionTime = completionTimeOffsetDateTime == null ? null : completionTimeOffsetDateTime.toInstant();

        return new TaskRunSnapshot(
                resultSet.getObject("workflow_run_id", UUID.class).toString(),
                resultSet.getString("task_id"),
                TaskRunStatus.valueOf(resultSet.getString("task_run_status")),
                SuccessorProcessingStatus.valueOf(resultSet.getString("successor_processing_status")),
                resultSet.getInt("attempt_count"),
                resultSet.getInt("failed_execution_count"),
                resultSet.getInt("lease_recovery_count"),
                resultSet.getString("idempotency_key"),
                resolvedInput,
                output,
                lastFailure,
                resultSet.getString("scheduler_id"),
                successorProcessingLeaseExpirationTime,
                nextAttemptTime,
                resultSet.getObject("creation_time", OffsetDateTime.class).toInstant(),
                readyTime,
                startTime,
                completionTime,
                taskSkipType,
                resultSet.getString("skip_reason"),
                resultSet.getString("cancellation_reason"),
                resultSet.getLong("version")
        );
    }

    private TaskRunSnapshot mapTaskRunSnapshot(ResultSet resultSet, String prefix) throws SQLException {
        String resolvedInputJsonString = resultSet.getString(prefix + "resolved_input");
        String outputJsonString = resultSet.getString(prefix + "output");
        String lastFailureJsonString = resultSet.getString(prefix + "last_failure");

        Map<String, Object> resolvedInput;
        Map<String, Object> output;
        TaskFailureJson lastFailureJson;

        try {

            resolvedInput = resolvedInputJsonString == null ? null : objectMapper.readValue(resolvedInputJsonString, new TypeReference<Map<String, Object>>() {});
            output = outputJsonString == null ? null : objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            lastFailureJson = lastFailureJsonString == null ? null : objectMapper.readValue(lastFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure lastFailure;

        if (lastFailureJson != null) {
            lastFailure = new TaskFailure(
                    lastFailureJson.type,
                    lastFailureJson.phase,
                    lastFailureJson.retryability,
                    lastFailureJson.code,
                    lastFailureJson.message,
                    lastFailureJson.exception_type,
                    lastFailureJson.details
            );
        } else {
            lastFailure = null;
        }

        String taskSkipTypeString = resultSet.getString(prefix + "task_skip_type");
        TaskSkipType taskSkipType = taskSkipTypeString == null ? null : TaskSkipType.valueOf(taskSkipTypeString);

        OffsetDateTime successorProcessingLeaseExpirationTimeOffsetDateTime = resultSet.getObject(prefix + "successor_processing_lease_expiration_time", OffsetDateTime.class);
        OffsetDateTime nextAttemptTimeOffsetDateTime = resultSet.getObject(prefix + "next_attempt_time", OffsetDateTime.class);
        OffsetDateTime readyTimeOffsetDateTime = resultSet.getObject(prefix + "ready_time", OffsetDateTime.class);
        OffsetDateTime startTimeOffsetDateTime = resultSet.getObject(prefix + "start_time", OffsetDateTime.class);
        OffsetDateTime completionTimeOffsetDateTime = resultSet.getObject(prefix + "completion_time", OffsetDateTime.class);

        Instant successorProcessingLeaseExpirationTime = successorProcessingLeaseExpirationTimeOffsetDateTime == null ? null : successorProcessingLeaseExpirationTimeOffsetDateTime.toInstant();
        Instant nextAttemptTime = nextAttemptTimeOffsetDateTime == null ? null : nextAttemptTimeOffsetDateTime.toInstant();
        Instant readyTime = readyTimeOffsetDateTime == null ? null : readyTimeOffsetDateTime.toInstant();
        Instant startTime = startTimeOffsetDateTime == null ? null : startTimeOffsetDateTime.toInstant();
        Instant completionTime = completionTimeOffsetDateTime == null ? null : completionTimeOffsetDateTime.toInstant();

        return new TaskRunSnapshot(
                resultSet.getObject(prefix + "workflow_run_id", UUID.class).toString(),
                resultSet.getString(prefix + "task_id"),
                TaskRunStatus.valueOf(resultSet.getString(prefix + "task_run_status")),
                SuccessorProcessingStatus.valueOf(resultSet.getString(prefix + "successor_processing_status")),
                resultSet.getInt(prefix + "attempt_count"),
                resultSet.getInt(prefix + "failed_execution_count"),
                resultSet.getInt(prefix + "lease_recovery_count"),
                resultSet.getString(prefix + "idempotency_key"),
                resolvedInput,
                output,
                lastFailure,
                resultSet.getString(prefix + "scheduler_id"),
                successorProcessingLeaseExpirationTime,
                nextAttemptTime,
                resultSet.getObject(prefix + "creation_time", OffsetDateTime.class).toInstant(),
                readyTime,
                startTime,
                completionTime,
                taskSkipType,
                resultSet.getString(prefix + "skip_reason"),
                resultSet.getString(prefix + "cancellation_reason"),
                resultSet.getLong(prefix + "version")
        );
    }

    private TaskAttemptSnapshot mapTaskAttemptSnapshot(ResultSet resultSet) throws SQLException {
        String outputJsonString = resultSet.getString("output");
        String taskFailureJsonString = resultSet.getString("task_failure");

        Map<String, Object> output;
        TaskFailureJson taskFailureJson;

        try {
            output = outputJsonString == null ? null : objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            taskFailureJson = taskFailureJsonString == null ? null : objectMapper.readValue(taskFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure taskFailure;

        if (taskFailureJson != null) {
            taskFailure = new TaskFailure(
                    taskFailureJson.type,
                    taskFailureJson.phase,
                    taskFailureJson.retryability,
                    taskFailureJson.code,
                    taskFailureJson.message,
                    taskFailureJson.exception_type,
                    taskFailureJson.details
            );
        } else {
            taskFailure = null;
        }

        OffsetDateTime startTimeOffsetDateTime = resultSet.getObject("start_time", OffsetDateTime.class);
        OffsetDateTime completionTimeOffsetDateTime = resultSet.getObject("completion_time", OffsetDateTime.class);
        OffsetDateTime leaseExpirationTimeOffsetDateTime = resultSet.getObject("lease_expiration_time", OffsetDateTime.class);

        Instant startTime = startTimeOffsetDateTime == null ? null : startTimeOffsetDateTime.toInstant();
        Instant completionTime = completionTimeOffsetDateTime == null ? null : completionTimeOffsetDateTime.toInstant();
        Instant leaseExpirationTime = leaseExpirationTimeOffsetDateTime == null ? null : leaseExpirationTimeOffsetDateTime.toInstant();

        return new TaskAttemptSnapshot(
                resultSet.getString("attempt_id"),
                resultSet.getString("workflow_run_id"),
                resultSet.getString("task_id"),
                resultSet.getInt("attempt_number"),
                TaskAttemptStatus.valueOf(resultSet.getString("task_attempt_status")),
                startTime,
                completionTime,
                output,
                taskFailure,
                resultSet.getString("cancellation_reason"),
                resultSet.getString("worker_id"),
                leaseExpirationTime,
                resultSet.getLong("version")
        );
    }

    private TaskAttemptSnapshot mapTaskAttemptSnapshot(ResultSet resultSet, String prefix) throws SQLException {
        String outputJsonString = resultSet.getString(prefix + "output");
        String taskFailureJsonString = resultSet.getString(prefix + "task_failure");

        Map<String, Object> output;
        TaskFailureJson taskFailureJson;

        try {
            output = outputJsonString == null ? null : objectMapper.readValue(outputJsonString, new TypeReference<Map<String, Object>>() {});
            taskFailureJson = taskFailureJsonString == null ? null : objectMapper.readValue(taskFailureJsonString, TaskFailureJson.class);
        } catch (JsonProcessingException exception) {
            throw new ExecutionStateStorageException(exception.getMessage(), exception);
        }

        TaskFailure taskFailure;

        if (taskFailureJson != null) {
            taskFailure = new TaskFailure(
                    taskFailureJson.type,
                    taskFailureJson.phase,
                    taskFailureJson.retryability,
                    taskFailureJson.code,
                    taskFailureJson.message,
                    taskFailureJson.exception_type,
                    taskFailureJson.details
            );
        } else {
            taskFailure = null;
        }

        OffsetDateTime startTimeOffsetDateTime = resultSet.getObject(prefix + "start_time", OffsetDateTime.class);
        OffsetDateTime completionTimeOffsetDateTime = resultSet.getObject(prefix + "completion_time", OffsetDateTime.class);
        OffsetDateTime leaseExpirationTimeOffsetDateTime = resultSet.getObject(prefix + "lease_expiration_time", OffsetDateTime.class);

        Instant startTime = startTimeOffsetDateTime == null ? null : startTimeOffsetDateTime.toInstant();
        Instant completionTime = completionTimeOffsetDateTime == null ? null : completionTimeOffsetDateTime.toInstant();
        Instant leaseExpirationTime = leaseExpirationTimeOffsetDateTime == null ? null : leaseExpirationTimeOffsetDateTime.toInstant();

        return new TaskAttemptSnapshot(
                resultSet.getString(prefix + "attempt_id"),
                resultSet.getString(prefix + "workflow_run_id"),
                resultSet.getString(prefix + "task_id"),
                resultSet.getInt(prefix + "attempt_number"),
                TaskAttemptStatus.valueOf(resultSet.getString(prefix + "task_attempt_status")),
                startTime,
                completionTime,
                output,
                taskFailure,
                resultSet.getString(prefix + "cancellation_reason"),
                resultSet.getString(prefix + "worker_id"),
                leaseExpirationTime,
                resultSet.getLong(prefix + "version")
        );
    }
}