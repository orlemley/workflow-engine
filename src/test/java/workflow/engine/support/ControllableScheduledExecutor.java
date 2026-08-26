package workflow.engine.support;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.*;

public class ControllableScheduledExecutor extends AbstractExecutorService implements ScheduledExecutorService {
    private final Clock clock;
    private final PriorityQueue<ScheduledTask> scheduledTasks = new PriorityQueue<>();
    private boolean shutdown;
    private long sequence;

    public ControllableScheduledExecutor(Clock clock) {
        this.clock = clock;
    }

    @Override
    public ScheduledFuture<?> schedule(Runnable task, long delay, TimeUnit unit) {
        Instant scheduledRunTime = clock.instant().plusNanos(unit.toNanos(delay));

        ScheduledTask scheduledTask = new ScheduledTask(task, scheduledRunTime, sequence);

        sequence++;

        scheduledTasks.add(scheduledTask);

        return scheduledTask;
    }

    public boolean hasDueTasks() {
        ScheduledTask scheduledTask = scheduledTasks.peek();

        return (scheduledTask != null && !(scheduledTask.getScheduledRunTime().isAfter(clock.instant())));
    }

    public boolean runNextReadyTask() {
        ScheduledTask scheduledTask = scheduledTasks.peek();

        if (scheduledTask == null) {
            return false;
        }

        if (scheduledTask.getScheduledRunTime().isAfter(clock.instant())) {
            return false;
        }

        scheduledTasks.poll();

        runScheduledTask(scheduledTask);

        return true;
    }

    public void runReadyTasks() {
        while (runNextReadyTask()) {}
    }

    public int getScheduledTaskCount() {
        return scheduledTasks.size();
    }

    @Override
    public void execute(Runnable command) {
        schedule(command, 0, TimeUnit.NANOSECONDS);
    }

    @Override
    public void shutdown() {
        shutdown = true;
    }

    @Override
    public List<Runnable> shutdownNow() {
        shutdown = true;

        List<Runnable> remainingScheduledTasks = new ArrayList<>();

        for (ScheduledTask scheduledTask : scheduledTasks) {
            remainingScheduledTasks.add(scheduledTask.getTask());
        }

        scheduledTasks.clear();

        return remainingScheduledTasks;
    }

    @Override
    public boolean isShutdown() {
        return shutdown;
    }

    @Override
    public boolean isTerminated() {
        return (shutdown && scheduledTasks.isEmpty());
    }

    @Override
    public boolean awaitTermination(long timeout, TimeUnit unit) {
        return isTerminated();
    }

    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, long initialDelay, long delay, TimeUnit unit) {
        RepeatingScheduledTask scheduledTask =
                new RepeatingScheduledTask(
                        task,
                        clock.instant().plusNanos(
                                unit.toNanos(
                                        initialDelay
                                )
                        ),
                        unit.toNanos(delay),
                        sequence++
                );

        scheduledTasks.add(scheduledTask);

        return scheduledTask;
    }

    private void runScheduledTask(ScheduledTask scheduledTask) {
        if (scheduledTask.isCancelled()) {
            return;
        }

        scheduledTask.getTask().run();

        if (scheduledTask instanceof RepeatingScheduledTask && !(scheduledTask.isCancelled())) {
            RepeatingScheduledTask repeatingScheduledTask = (RepeatingScheduledTask) scheduledTask;

            repeatingScheduledTask.setScheduledRunTime(clock.instant().plusNanos(repeatingScheduledTask.getDelayNanoseconds()));

            scheduledTasks.add(repeatingScheduledTask);
        } else {
            scheduledTask.markDone();
        }
    }

    @Override
    public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
        throw new UnsupportedOperationException("Callable scheduling is not supported");
    }

    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long initialDelay, long period, TimeUnit unit) {
        throw new UnsupportedOperationException("Fixed rate scheduling is not supported");
    }
}