package workflow.engine;

import workflow.engine.compilation.*;
import workflow.engine.execution.*;
import workflow.engine.graph.TopologicalSorter;
import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.policy.FixedDurationTaskLeasePolicy;
import workflow.engine.policy.RetryDelayCalculator;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.resolution.TaskInputResolver;
import workflow.engine.resolution.TaskOutputProvider;
import workflow.engine.state.*;
import workflow.engine.state.memory.InMemoryExecutionStateManager;
import workflow.engine.support.ControllableExecutor;
import workflow.engine.support.ControllableScheduledExecutor;
import workflow.engine.support.MutableClock;
import workflow.engine.support.TestHelpers;
import workflow.engine.support.WorkflowEngineTestContext;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskRegistryBuilder;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.TaskDefinition;
import workflow.engine.workflow.WorkflowDefinition;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WorkflowEngineIntegrationTest {
    @Test
    void singleTaskWorkflowSucceeds() {
        WorkflowEngineTestContext context = createTestContext();

        TaskDefinition taskDefinition = new TaskDefinition("task-1", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.none(), null, false);

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(taskDefinition);

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.runUntilIdle();

        WorkflowRunSnapshot workflowRun = context.workflowEngine.getRun(workflowRunId);

        TaskRunSnapshot taskRun = context.stateManager.getTaskRun(workflowRunId, "task-1");

        List<TaskAttemptSnapshot> taskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(WorkflowRunStatus.SUCCEEDED, workflowRun.getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, taskRun.getTaskRunStatus());
        assertEquals(1, taskRun.getAttemptCount());
        assertEquals(1, taskAttempts.size());
        assertEquals(TaskAttemptStatus.SUCCEEDED, taskAttempts.get(0).getTaskAttemptStatus());

        assertEquals(Map.of("exampleOutput", "example text executed"), taskRun.getOutput());
    }

    @Test
    void taskChainSucceeds() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", new TaskType("basic", 1), Map.of("exampleInput", "example text 1"), RetryPolicy.none(), null, false));
        workflowDefinition.addTask(new TaskDefinition("task-2", new TaskType("basic", 1), Map.of("exampleInput", "example text 2"), RetryPolicy.none(), null, false));
        workflowDefinition.addTask(new TaskDefinition("task-3", new TaskType("basic", 1), Map.of("exampleInput", "example text 3"), RetryPolicy.none(), null, false));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
    }

    @Test
    void taskChainExecutesInDependencyOrder() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "example text 1"));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "example text 2"));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-3", "example text 3"));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.advanceExecutor.runUntilIdle();

        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());

        assertTrue(context.taskExecutor.runNextTask());
        context.advanceExecutor.runUntilIdle();

        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());

        assertTrue(context.taskExecutor.runNextTask());
        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
    }

    @Test
    void taskDiamondWaitsForDependencies() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "example text 1"));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "example text 2"));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-3", "example text 3"));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-4", "example text 4"));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-1", "task-3");
        workflowDefinition.addDependency("task-2", "task-4");
        workflowDefinition.addDependency("task-3", "task-4");

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.advanceExecutor.runUntilIdle();

        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-4").getTaskRunStatus());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(2, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-4").getTaskRunStatus());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.PENDING, context.stateManager.getTaskRun(workflowRunId, "task-4").getTaskRunStatus());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-4").getTaskRunStatus());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-4").getTaskRunStatus());
    }

    @Test
    void retryableFailureSucceedsOnSecondAttempt() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(
                new TaskDefinition(
                        "task-1",
                        new TaskType("fail.then.succeed", 1),
                        Map.of(
                                "exampleInput", "example text",
                                "failuresBeforeSuccess", 1
                        ),
                        RetryPolicy.fixedDelay(3, 1000),
                        null,
                        false
                )
        );

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.runUntilIdle();

        TaskRunSnapshot waitingTask = context.stateManager.getTaskRun(workflowRunId, "task-1");

        assertEquals(TaskRunStatus.RETRY_WAIT, waitingTask.getTaskRunStatus());
        assertEquals(1, waitingTask.getAttemptCount());

        List<TaskAttemptSnapshot> firstAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(1, firstAttempts.size());
        assertEquals(TaskAttemptStatus.FAILED, firstAttempts.get(0).getTaskAttemptStatus());

        context.clock.advanceSeconds(1);
        context.scheduledExecutor.runReadyTasks();
        context.runUntilIdle();

        WorkflowRunSnapshot workflowRun = context.workflowEngine.getRun(workflowRunId);
        TaskRunSnapshot taskRun = context.stateManager.getTaskRun(workflowRunId, "task-1");
        List<TaskAttemptSnapshot> allTaskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(WorkflowRunStatus.SUCCEEDED, workflowRun.getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, taskRun.getTaskRunStatus());
        assertEquals(2, taskRun.getAttemptCount());
        assertEquals(2, allTaskAttempts.size());
        assertEquals(TaskAttemptStatus.FAILED, allTaskAttempts.get(0).getTaskAttemptStatus());
        assertEquals(TaskAttemptStatus.SUCCEEDED, allTaskAttempts.get(1).getTaskAttemptStatus());
    }

    @Test
    void retryableFailureFailsAfterMaximumAttempts() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(
                new TaskDefinition(
                        "task-1",
                        new TaskType("fail.then.succeed", 1),
                        Map.of(
                                "exampleInput", "example text",
                                "failuresBeforeSuccess", 3
                        ),
                        RetryPolicy.fixedDelay(3, 1000),
                        null,
                        false
                )
        );

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.runUntilIdle();

        context.clock.advanceSeconds(1);
        context.scheduledExecutor.runReadyTasks();
        context.runUntilIdle();

        context.clock.advanceSeconds(1);
        context.scheduledExecutor.runReadyTasks();
        context.runUntilIdle();

        WorkflowRunSnapshot workflowRun = context.workflowEngine.getRun(workflowRunId);
        TaskRunSnapshot taskRun = context.stateManager.getTaskRun(workflowRunId, "task-1");
        List<TaskAttemptSnapshot> taskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(WorkflowRunStatus.FAILED, workflowRun.getWorkflowRunStatus());
        assertEquals(TaskRunStatus.FAILED, taskRun.getTaskRunStatus());
        assertEquals(3, taskAttempts.size());
        assertEquals(3, taskRun.getAttemptCount());
    }

    @Test
    void failedTaskSkipsDownstreamTasks() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(
                new TaskDefinition(
                        "task-1",
                        new TaskType("fail.then.succeed", 1),
                        Map.of(
                                "exampleInput", "example text",
                                "failuresBeforeSuccess", 3
                        ),
                        RetryPolicy.none(),
                        null,
                        false
                )
        );

        workflowDefinition.addTask(new TaskDefinition("task-2", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.none(), null, false));
        workflowDefinition.addTask(new TaskDefinition("task-3", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.none(), null, false));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.runUntilIdle();

        assertEquals(TaskRunStatus.FAILED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SKIPPED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.SKIPPED, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
        assertEquals(WorkflowRunStatus.FAILED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
    }

    @Test
    void expiredAttemptIsRecoveredAndRetried() {
        WorkflowEngineTestContext context = createTestContext();

        TaskDefinition taskDefinition = new TaskDefinition("task-1", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.fixedDelay(3, 1000), null, false);
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");
        workflowDefinition.addTask(taskDefinition);

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.advanceExecutor.runUntilIdle();

        TaskRunSnapshot runningTask = context.stateManager.getTaskRun(workflowRunId, "task-1");

        assertEquals(TaskRunStatus.RUNNING, runningTask.getTaskRunStatus());
        assertEquals(1, context.taskExecutor.getQueuedTaskCount());

        List<TaskAttemptSnapshot> firstTaskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(1, firstTaskAttempts.size());

        Instant leaseExpirationTime = firstTaskAttempts.get(0).getLeaseExpirationTime();

        context.clock.setInstant(leaseExpirationTime);

        context.scheduledExecutor.runReadyTasks();
        context.advanceExecutor.runUntilIdle();

        TaskRunSnapshot recoveredTaskRun = context.stateManager.getTaskRun(workflowRunId, taskDefinition.getId());

        assertEquals(TaskRunStatus.RUNNING, recoveredTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.ABANDONED, context.stateManager.getTaskAttempts(workflowRunId, "task-1").get(0).getTaskAttemptStatus());

        context.advanceExecutor.runUntilIdle();

        List<TaskAttemptSnapshot> secondTaskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(2, secondTaskAttempts.size());
        assertEquals(TaskAttemptStatus.ABANDONED, secondTaskAttempts.get(0).getTaskAttemptStatus());
        assertEquals(TaskAttemptStatus.RUNNING, secondTaskAttempts.get(1).getTaskAttemptStatus());
        assertEquals(2, context.taskExecutor.getQueuedTaskCount());

        // Normally the first one would have expired during task execution, not be executed after expiring,
        // so I just assume that the last one's expiration counts as its execution since what happened during execution wasn't important except that it expired
        context.taskExecutor.removeNextTask();
        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());

        List<TaskAttemptSnapshot> thirdTaskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(TaskAttemptStatus.SUCCEEDED, thirdTaskAttempts.get(1).getTaskAttemptStatus());
    }

    @Test
    void abandonedAttemptCannotCommitAfterRecovery() {
        WorkflowEngineTestContext context = createTestContext();

        TaskDefinition taskDefinition = new TaskDefinition("task-1", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.fixedDelay(3, 1000), null, false);
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");
        workflowDefinition.addTask(taskDefinition);

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.advanceExecutor.runUntilIdle();

        List<TaskAttemptSnapshot> firstTaskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        Instant leaseExpirationTime = firstTaskAttempts.get(0).getLeaseExpirationTime();

        context.clock.setInstant(leaseExpirationTime);

        context.scheduledExecutor.runReadyTasks();
        context.advanceExecutor.runUntilIdle();

        TaskRunSnapshot recoveredTaskRun = context.stateManager.getTaskRun(workflowRunId, taskDefinition.getId());

        assertEquals(TaskRunStatus.RUNNING, recoveredTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.ABANDONED, context.stateManager.getTaskAttempts(workflowRunId, "task-1").get(0).getTaskAttemptStatus());

        context.advanceExecutor.runUntilIdle();

        assertEquals(2, context.taskExecutor.getQueuedTaskCount());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        TaskRunSnapshot staleAttemptDoneTaskRun = context.stateManager.getTaskRun(workflowRunId, "task-1");

        assertNotEquals(TaskRunStatus.SUCCEEDED, staleAttemptDoneTaskRun.getTaskRunStatus());

        List<TaskAttemptSnapshot> secondTaskAttempts = context.stateManager.getTaskAttempts(workflowRunId, "task-1");

        assertEquals(TaskAttemptStatus.ABANDONED, secondTaskAttempts.get(0).getTaskAttemptStatus());
        assertEquals(TaskAttemptStatus.RUNNING, secondTaskAttempts.get(1).getTaskAttemptStatus());

        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
    }

    @Test
    void failedDiamondTaskSkipsBottomTask() {
        WorkflowEngineTestContext context = createTestContext();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "example text 1"));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "example text 2"));
        workflowDefinition.addTask(new TaskDefinition("task-3", new TaskType("fail.then.succeed", 1), Map.of("exampleInput", "example text", "failuresBeforeSuccess", 1), RetryPolicy.none(), null, false));
        workflowDefinition.addTask(TestHelpers.createBasicTaskWithInputField("task-4", "example text 4"));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-1", "task-3");
        workflowDefinition.addDependency("task-2", "task-4");
        workflowDefinition.addDependency("task-3", "task-4");

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.advanceExecutor.runUntilIdle();
        context.taskExecutor.runNextTask();
        context.advanceExecutor.runUntilIdle();
        context.taskExecutor.runUntilIdle();
        context.advanceExecutor.runUntilIdle();
        context.taskExecutor.runNextTask(); // shouldn't run anything
        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.FAILED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-2").getTaskRunStatus());
        assertEquals(TaskRunStatus.FAILED, context.stateManager.getTaskRun(workflowRunId, "task-3").getTaskRunStatus());
        assertEquals(TaskRunStatus.SKIPPED, context.stateManager.getTaskRun(workflowRunId, "task-4").getTaskRunStatus());
    }

    @Test
    void storedCompiledWorkflowCanBeSubmittedMoreThanOnce() {
        WorkflowEngineTestContext context = createTestContext();

        TaskDefinition taskDefinition = new TaskDefinition("task-1", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.fixedDelay(3, 1000), null, false);
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");
        workflowDefinition.addTask(taskDefinition);

        CompiledWorkflow compiledWorkflow = context.workflowEngine.compile(workflowDefinition);

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = context.stateManager.storeCompiledWorkflow(compiledWorkflow.getId(), null, compiledWorkflow);

        String firstWorkflowRunId = context.workflowEngine.submitStoredCompiledWorkflow(compiledWorkflowSnapshot.getCompiledWorkflowId());
        String secondWorkflowRunId = context.workflowEngine.submitStoredCompiledWorkflow(compiledWorkflowSnapshot.getCompiledWorkflowId());

        assertNotEquals(firstWorkflowRunId, secondWorkflowRunId);

        context.advanceExecutor.runUntilIdle();
        context.taskExecutor.runUntilIdle();
        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(firstWorkflowRunId).getWorkflowRunStatus());
        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(secondWorkflowRunId).getWorkflowRunStatus());
    }

    @Test
    void workflowDoesNotCompleteUntilTaskAndAdvanceLoopFinish() {
        WorkflowEngineTestContext context = createTestContext();

        TaskDefinition taskDefinition = new TaskDefinition("task-1", new TaskType("basic", 1), Map.of("exampleInput", "example text"), RetryPolicy.fixedDelay(3, 1000), null, false);
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");
        workflowDefinition.addTask(taskDefinition);

        String workflowRunId = context.workflowEngine.submitWorkflow(workflowDefinition);

        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.RUNNING, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.RUNNING, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());

        context.taskExecutor.runNextTask();

        assertEquals(WorkflowRunStatus.RUNNING, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());

        context.advanceExecutor.runUntilIdle();

        assertEquals(WorkflowRunStatus.SUCCEEDED, context.workflowEngine.getRun(workflowRunId).getWorkflowRunStatus());
        assertEquals(TaskRunStatus.SUCCEEDED, context.stateManager.getTaskRun(workflowRunId, "task-1").getTaskRunStatus());
    }

    private WorkflowEngineTestContext createTestContext() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);

        TaskRegistryBuilder registryBuilder = new TaskRegistryBuilder();
        registryBuilder.register(TestHelpers.createBasicTestRegistration(new TaskType("basic", 1)));
        registryBuilder.register(TestHelpers.createFailThenSucceedTestRegistration(new TaskType("fail.then.succeed", 1)));
        TaskRegistry taskRegistry = registryBuilder.buildTaskRegistry();

        WorkflowCompiler workflowCompiler = new WorkflowCompiler(taskRegistry, new TopologicalSorter(), new ReferenceCollector(), new TaskConditionCompiler(new ValueCompiler()));

        ExecutionStateManager stateManager = new InMemoryExecutionStateManager(clock, new CompiledWorkflowHasher());

        String schedulerId = "scheduler-1";

        ControllableScheduledExecutor scheduledExecutor = new ControllableScheduledExecutor(clock);

        WorkflowWakeUpService workflowWakeUpService = new WorkflowWakeUpService(scheduledExecutor, clock);
        AttemptHeartbeatService attemptHeartbeatService = new AttemptHeartbeatService(stateManager, scheduledExecutor, workflowWakeUpService, Duration.ofSeconds(20), Duration.ofSeconds(15));

        TaskInputResolver inputResolver = new TaskInputResolver(new TaskOutputProvider(stateManager));

        ValueValidator valueValidator = new ValueValidator();

        TaskExecutor taskExecutor = new TaskExecutor(valueValidator);

        TaskWorker taskWorker = new TaskWorker(stateManager, workflowWakeUpService, attemptHeartbeatService, inputResolver, valueValidator, taskExecutor, taskRegistry, new RetryDelayCalculator(), clock);

        ControllableExecutor taskDispatcherExecutor = new ControllableExecutor();

        TaskDispatcher taskDispatcher = new TaskDispatcher(taskDispatcherExecutor, taskWorker, 4);
        Duration schedulerLeaseDuration = Duration.ofMinutes(3);

        TaskScheduler taskScheduler = new TaskScheduler(clock, schedulerId, new FixedDurationTaskLeasePolicy(Duration.ofSeconds(60), Duration.ofSeconds(20), 3), new FixedDurationTaskLeasePolicy(Duration.ofSeconds(60), Duration.ofSeconds(20)), new ConditionEvaluator(), new TaskInputResolver(new TaskOutputProvider(stateManager)), stateManager, workflowWakeUpService, taskDispatcher);

        ControllableExecutor advanceExecutor = new ControllableExecutor();

        WorkflowAdvanceDispatcher advanceDispatcher = new WorkflowAdvanceDispatcher(advanceExecutor, taskScheduler, taskDispatcher);

        workflowWakeUpService.setWorkflowAdvanceDispatcher(advanceDispatcher);
        taskDispatcher.setWorkflowAdvanceDispatcher(advanceDispatcher);

        ControllableScheduledExecutor reconciliationExecutorService = new ControllableScheduledExecutor(clock);

        WorkflowReconciliationService workflowReconciliationService = new WorkflowReconciliationService(schedulerId, schedulerLeaseDuration, stateManager, advanceDispatcher, workflowWakeUpService, reconciliationExecutorService);

        WorkflowEngineCloseables closeables = new WorkflowEngineCloseables(advanceDispatcher, taskDispatcher, scheduledExecutor, workflowReconciliationService);

        WorkflowEngine workflowEngine = new WorkflowEngine(workflowCompiler, stateManager, advanceDispatcher, workflowWakeUpService, workflowReconciliationService, closeables, clock, schedulerId, schedulerLeaseDuration);

        return new WorkflowEngineTestContext(clock, stateManager, workflowEngine, taskDispatcherExecutor, advanceExecutor, scheduledExecutor);
    }
}