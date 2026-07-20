package engine.execution;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;
import engine.policy.RetryPolicy;

class OldTaskExecutorTest {

    @Test
    void successfulTaskReturnsSuccessResult() {
        OldTaskExecutor oldTaskExecutor = new OldTaskExecutor();

        WorkflowTask task = new SuccessTestTask();

        TaskExecutionResult result = oldTaskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.none());

        assertEquals(TaskStatus.SUCCESS, result.getStatus());
        assertEquals("success output", result.getOutput());
    }

    @Test
    void failingTaskReturnsFailedResult() {
        OldTaskExecutor oldTaskExecutor = new OldTaskExecutor();

        WorkflowTask task = new FailureTestTask();

        TaskExecutionResult result = oldTaskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.none());

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertEquals("failure message", result.getMessage());
    }

    @Test
    void throwingTaskReturnsFailedResult() {
        OldTaskExecutor oldTaskExecutor = new OldTaskExecutor();

        WorkflowTask task = new ThrowTestTask();

        TaskExecutionResult result = oldTaskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.none());

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertTrue(result.getMessage().contains("thrown exception"));
    }

    @Test
    void failThenSucceedTaskSucceedsWhenEnoughAttempts() {
        OldTaskExecutor oldTaskExecutor = new OldTaskExecutor();

        WorkflowTask task = new FailThenSucceedTestTask();

        TaskExecutionResult result = oldTaskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.fixedDelay(3, 0));

        assertEquals(TaskStatus.SUCCESS, result.getStatus());
        assertEquals("Succeeded on attempt 3", result.getOutput());
    }

    @Test
    void failThenSucceedTaskFailsWhenNotEnoughAttempts() {
        OldTaskExecutor oldTaskExecutor = new OldTaskExecutor();

        WorkflowTask task = new FailThenSucceedTestTask();

        TaskExecutionResult result = oldTaskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.fixedDelay(2, 0));

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertEquals("Failed attempt 2", result.getMessage());
    }

    private static class SuccessTestTask implements WorkflowTask {
        @Override
        public TaskResult execute(TaskContext context) {
            return TaskResult.success("success output", "success message");
        }
    }

    private static class FailureTestTask implements WorkflowTask {
        @Override
        public TaskResult execute(TaskContext context) {
            return TaskResult.failure("failure message");
        }
    }

    private static class ThrowTestTask implements WorkflowTask {
        @Override
        public TaskResult execute(TaskContext context) {
            throw new RuntimeException("thrown exception");
        }
    }

    private static class FailThenSucceedTestTask implements WorkflowTask {
        private int attempt = 1;

        @Override
        public TaskResult execute(TaskContext context) {
            if (attempt <= 2) {
                attempt++;
                return TaskResult.failure("Failed attempt " + (attempt - 1));
            } else {
                return TaskResult.success("Succeeded on attempt " + attempt, null);
            }
        }
    }
}