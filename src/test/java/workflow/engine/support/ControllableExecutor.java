package workflow.engine.support;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public class ControllableExecutor extends AbstractExecutorService {
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private boolean shutdown;

    @Override
    public void execute(Runnable task) {
        if (shutdown) {
            throw new RejectedExecutionException("Executor is shut down");
        }

        tasks.add(task);
    }

    public boolean hasTasks() {
        return !(tasks.isEmpty());
    }

    public int getQueuedTaskCount() {
        return tasks.size();
    }

    public boolean runNextTask() {
        Runnable task = tasks.poll();

        if (task == null) {
            return false;
        }

        task.run();

        return true;
    }

    public boolean removeNextTask() {
        Runnable task = tasks.poll();

        if (task == null) {
            return false;
        }

        return true;
    }

    public void runUntilIdle() {
        while (runNextTask()) {}
    }

    @Override
    public void shutdown() {
        shutdown = true;
    }

    @Override
    public List<Runnable> shutdownNow() {
        shutdown = true;

        List<Runnable> remainingTasks = List.copyOf(tasks);

        tasks.clear();

        return remainingTasks;
    }

    @Override
    public boolean isShutdown() {
        return shutdown;
    }

    @Override
    public boolean isTerminated() {
        return (shutdown && tasks.isEmpty());
    }

    @Override
    public boolean awaitTermination(long timeout, TimeUnit unit) {
        return isTerminated();
    }
}