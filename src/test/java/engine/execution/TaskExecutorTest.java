package engine.execution;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;
import engine.policy.RetryPolicy;

class TaskExecutorTest {

    @Test
    void successfulTaskReturnsSuccessResult() {
        TaskExecutor taskExecutor = new TaskExecutor();

        WorkflowTask task = new SuccessTestTask();

        TaskExecutionResult result = taskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.none());

        assertEquals(TaskStatus.SUCCESS, result.getStatus());
        assertEquals("success output", result.getOutput());
    }

    @Test
    void failingTaskReturnsFailedResult() {
        TaskExecutor taskExecutor = new TaskExecutor();

        WorkflowTask task = new FailureTestTask();

        TaskExecutionResult result = taskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.none());

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertEquals("failure message", result.getErrorMessage());
    }

    @Test
    void throwingTaskReturnsFailedResult() {
        TaskExecutor taskExecutor = new TaskExecutor();

        WorkflowTask task = new ThrowTestTask();

        TaskExecutionResult result = taskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.none());

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertTrue(result.getErrorMessage().contains("thrown exception"));
    }

    @Test
    void failThenSucceedTaskSucceedsWhenEnoughAttempts() {
        TaskExecutor taskExecutor = new TaskExecutor();

        WorkflowTask task = new FailThenSucceedTestTask();

        TaskExecutionResult result = taskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.fixedDelay(3, 0));

        assertEquals(TaskStatus.SUCCESS, result.getStatus());
        assertEquals("Succeeded on attempt 3", result.getOutput());
    }

    @Test
    void failThenSucceedTaskFailsWhenNotEnoughAttempts() {
        TaskExecutor taskExecutor = new TaskExecutor();

        WorkflowTask task = new FailThenSucceedTestTask();

        TaskExecutionResult result = taskExecutor.execute("task-1", task, new TaskContext(), RetryPolicy.fixedDelay(2, 0));

        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertEquals("Failed attempt 2", result.getErrorMessage());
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