package workflow.engine.state.database;

import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.state.*;
import workflow.engine.support.MutableClock;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import com.fasterxml.jackson.databind.ObjectMapper;
import workflow.engine.state.*;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.postgresql.core.Oid.UUID;

@Testcontainers
class DatabaseExecutionStateManagerTest extends ExecutionStateManagerTest {
    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16")
                    .withDatabaseName("engine_test")
                    .withUsername("test")
                    .withPassword("test");

    private DataSource dataSource;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CompiledValueJsonConverter compiledValueJsonConverter = new CompiledValueJsonConverter();
    protected final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    protected final MutableClock mutableClock = new MutableClock(currentTime, ZoneOffset.UTC);

    @BeforeAll
    static void migrateDatabase() {
        Flyway flyway = Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();
    }

    @BeforeEach
    void setUpDatabase() throws SQLException {
        PGSimpleDataSource pgDataSource = new PGSimpleDataSource();

        pgDataSource.setURL(postgres.getJdbcUrl());
        pgDataSource.setUser(postgres.getUsername());
        pgDataSource.setPassword(postgres.getPassword());

        dataSource = pgDataSource;

        try (
                Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()
        ) {
            statement.execute("""
                TRUNCATE TABLE
                    task_attempts,
                    task_runs,
                    workflow_runs,
                    compiled_workflows
                RESTART IDENTITY
                CASCADE
                """);
        }
    }

    @Test
    void onlyOneConcurrentWorkflowCreationSucceeds() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        CompiledWorkflow compiledWorkflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow);

        String compiledWorkflowId = compiledWorkflowSnapshot.getCompiledWorkflowId();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Optional<WorkflowRunSnapshot>> firstFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflowId, "scheduler-1", Duration.ofMinutes(3))
            );

            Future<Optional<WorkflowRunSnapshot>> secondFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflowId, "scheduler-1", Duration.ofMinutes(3))
            );

            ready.await();
            start.countDown();

            Optional<WorkflowRunSnapshot> firstOptionalWorkflowRun = firstFuture.get(5, TimeUnit.SECONDS);
            Optional<WorkflowRunSnapshot> secondOptionalWorkflowRun = secondFuture.get(5, TimeUnit.SECONDS);

            int successfulCreations = 0;

            if (firstOptionalWorkflowRun.isPresent()) {
                successfulCreations++;
            }

            if (secondOptionalWorkflowRun.isPresent()) {
                successfulCreations++;
            }

            assertEquals(1, successfulCreations);

            WorkflowRunSnapshot createdWorkflowRun = stateManager.getWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e");

            assertNotNull(createdWorkflowRun);

            Map<String, TaskRunSnapshot> taskRuns = stateManager.getTaskRuns("368a79fc-23bf-4819-96af-f74590ebee7e");

            assertEquals(1, taskRuns.size());
            assertTrue(taskRuns.containsKey("task-1"));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void onlyOneConcurrentTaskClaimSucceeds() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        startWorkflowAndMarkTaskReady(stateManager);

        TaskRunSnapshot readyTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        long expectedVersion = readyTaskRun.getVersion();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Optional<TaskAttemptSnapshotResult>> firstFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", mutableClock.instant(), "worker-1", mutableClock.instant().plusSeconds(30), expectedVersion))
            );

            Future<Optional<TaskAttemptSnapshotResult>> secondFuture =
                    submitAtBarrier(
                            executor,
                            ready,
                            start,
                            () -> stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", mutableClock.instant(), "worker-2", mutableClock.instant().plusSeconds(30), expectedVersion))
                    );

            ready.await();
            start.countDown();

            Optional<TaskAttemptSnapshotResult> firstOptionalTaskAttemptSnapshotResult = firstFuture.get(5, TimeUnit.SECONDS);
            Optional<TaskAttemptSnapshotResult> secondOptionalTaskAttemptSnapshotResult = secondFuture.get(5, TimeUnit.SECONDS);

            int successfulClaims = 0;

            if (firstOptionalTaskAttemptSnapshotResult.isPresent()) {
                successfulClaims++;
            }

            if (secondOptionalTaskAttemptSnapshotResult.isPresent()) {
                successfulClaims++;
            }

            assertEquals(1, successfulClaims);

            TaskRunSnapshot claimedTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

            List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

            assertEquals(TaskRunStatus.RUNNING, claimedTaskRun.getTaskRunStatus());
            assertEquals(1, claimedTaskRun.getAttemptCount());
            assertEquals(1, taskAttempts.size());

            String attemptWorkerId = taskAttempts.get(0).getWorkerId();

            assertTrue(attemptWorkerId.equals("worker-1") || attemptWorkerId.equals("worker-2"));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void onlyOneConcurrentSuccessorProcessingClaimSucceeds() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        long expectedVersion = succeededTaskRun.getVersion();

        Instant claimTime = mutableClock.instant();
        Instant leaseExpirationTime = claimTime.plusSeconds(30);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Optional<TaskRunSnapshot>> firstFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", claimTime, leaseExpirationTime, expectedVersion)
            );

            Future<Optional<TaskRunSnapshot>> secondFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-2", claimTime, leaseExpirationTime, expectedVersion)
            );

            ready.await();
            start.countDown();

            Optional<TaskRunSnapshot> firstOptionalTaskRun = firstFuture.get(5, TimeUnit.SECONDS);
            Optional<TaskRunSnapshot> secondOptionalTaskRun = secondFuture.get(5, TimeUnit.SECONDS);

            int successfulClaims = 0;

            if (firstOptionalTaskRun.isPresent()) {
                successfulClaims++;
            }

            if (secondOptionalTaskRun.isPresent()) {
                successfulClaims++;
            }

            assertEquals(1, successfulClaims);

            TaskRunSnapshot claimedSuccessorProcessingTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

            assertEquals(SuccessorProcessingStatus.PROCESSING, claimedSuccessorProcessingTaskRun.getSuccessorProcessingStatus());

            String taskSchedulerId = claimedSuccessorProcessingTaskRun.getSchedulerId();

            assertNotNull(claimedSuccessorProcessingTaskRun.getSchedulerId());

            assertTrue(taskSchedulerId.equals("scheduler-1") || taskSchedulerId.equals("scheduler-2"));
            assertEquals(leaseExpirationTime, claimedSuccessorProcessingTaskRun.getSuccessorProcessingLeaseExpirationTime());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void attemptSucceedRacingWorkflowCancellationDoesNotLeavePartialState() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimTaskAttemptSnapshotResult = claimTask(stateManager);

        TaskRunSnapshot runningTaskRun = claimTaskAttemptSnapshotResult.getTaskRunSnapshot();
        TaskAttemptSnapshot runningTaskAttempt = claimTaskAttemptSnapshotResult.getTaskAttemptSnapshot();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Optional<TaskRunSnapshot>> succeedFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.tryMarkAttemptSucceeded(
                            runningTaskAttempt.getAttemptId(),
                            "worker-1",
                            Map.of(
                                    "exampleOutput",
                                    "example text executed"
                            ),
                            mutableClock.instant()
                                    .plusSeconds(1),
                            runningTaskRun.getVersion(),
                            runningTaskAttempt.getVersion()
                    )
            );

            Future<WorkflowRunSnapshot> cancellationFuture = submitAtBarrier(
                    executor,
                    ready,
                    start,
                    () -> stateManager.cancelWorkflow("368a79fc-23bf-4819-96af-f74590ebee7e", "test cancellation", mutableClock.instant().plusSeconds(2))
            );

            ready.await();
            start.countDown();

            Optional<TaskRunSnapshot> optionalSucceededTaskRun = succeedFuture.get(5, TimeUnit.SECONDS);
            WorkflowRunSnapshot cancelledWorkflowRun = cancellationFuture.get(5, TimeUnit.SECONDS);

            assertNotNull(cancelledWorkflowRun);

            WorkflowRunSnapshot finalWorkflowRun = stateManager.getWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e");
            TaskRunSnapshot finalTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");
            TaskAttemptSnapshot finalTaskAttempt = stateManager.getAttempt(runningTaskAttempt.getAttemptId());

            assertEquals(WorkflowRunStatus.CANCELLED, finalWorkflowRun.getWorkflowRunStatus());

            if (finalTaskAttempt.getTaskAttemptStatus() == TaskAttemptStatus.SUCCEEDED) {
                assertEquals(TaskRunStatus.SUCCEEDED, finalTaskRun.getTaskRunStatus());
            } else {
                assertEquals(TaskAttemptStatus.FAILED, finalTaskAttempt.getTaskAttemptStatus());
                assertEquals(TaskRunStatus.CANCELLED, finalTaskRun.getTaskRunStatus());
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void claimsUnleasedWorkflowRun() throws SQLException {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot workflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", java.time.Duration.ofHours(1));

        String sql = """
            UPDATE workflow_runs
            SET
                scheduler_id = NULL,
                scheduler_lease_expiration_time = NULL
            WHERE workflow_run_id = ?
            """;

        try (
                Connection connection = dataSource.getConnection();
                java.sql.PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, java.util.UUID.fromString(workflowRun.getWorkflowRunId()));

            assertEquals(1, statement.executeUpdate());
        }

        List<String> claimedWorkflowRunIds = stateManager.tryClaimExpiredWorkflowRuns("scheduler-2", java.time.Duration.ofHours(1), 25);

        WorkflowRunSnapshot claimedWorkflowRun = stateManager.getWorkflowRun(workflowRun.getWorkflowRunId());

        assertEquals(List.of(workflowRun.getWorkflowRunId()), claimedWorkflowRunIds);
        assertEquals("scheduler-2", claimedWorkflowRun.getSchedulerId());
        assertEquals(workflowRun.getSchedulerLeaseRound() + 1, claimedWorkflowRun.getSchedulerLeaseRound());
        assertTrue(stateManager.leasesWorkflowRun(workflowRun.getWorkflowRunId(), "scheduler-2"));
    }

    @Override
    protected ExecutionStateManager createStateManager(Clock clock) {
        return new DatabaseExecutionStateManager(dataSource, objectMapper, clock, new CompiledWorkflowHasher(), compiledValueJsonConverter);
    }

    @Override
    protected void expireSchedulerLease(ExecutionStateManager stateManager, String workflowRunId) throws SQLException {
        String sql = """
            UPDATE workflow_runs
            SET scheduler_lease_expiration_time = clock_timestamp() - INTERVAL '1 second'
            WHERE workflow_run_id = ?
            """;

        try (
                Connection connection = dataSource.getConnection();
                java.sql.PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, java.util.UUID.fromString(workflowRunId));

            assertEquals(1, statement.executeUpdate());
        }
    }

    private <T> Future<T> submitAtBarrier(
            ExecutorService executor,
            CountDownLatch ready,
            CountDownLatch start,
            Callable<T> operation
    ) {
        return executor.submit(() -> {
            ready.countDown();
            start.await();

            return operation.call();
        });
    }
}