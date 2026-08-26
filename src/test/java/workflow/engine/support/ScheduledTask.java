package workflow.engine.support;

import java.time.Instant;
import java.util.concurrent.Delayed;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ScheduledTask implements ScheduledFuture<Object> {
    protected final Runnable task;
    protected Instant scheduledRunTime;
    protected final long sequence;
    protected boolean cancelled;
    protected boolean done;

    public ScheduledTask(Runnable task, Instant scheduledRunTime, long sequence) {
        this.task = task;
        this.scheduledRunTime = scheduledRunTime;
        this.sequence = sequence;
    }

    public void run() {
        if (cancelled) {
            return;
        }

        task.run();

        done = true;
    }

    public Runnable getTask() {
        return task;
    }

    public Instant getScheduledRunTime() {
        return scheduledRunTime;
    }

    public void markDone() {
        done = true;
    }

    public void setScheduledRunTime(Instant scheduledRunTime) {
        this.scheduledRunTime = scheduledRunTime;
    }

    @Override
    public long getDelay(TimeUnit unit) {
        return 0;
    }

    @Override
    public int compareTo(Delayed delayed) {
        ScheduledTask scheduledTask = (ScheduledTask) delayed;

        int timeComparison = scheduledRunTime.compareTo(scheduledTask.scheduledRunTime);

        if (timeComparison != 0) {
            return timeComparison;
        }

        return Long.compare(sequence, scheduledTask.sequence);
    }

    @Override
    public boolean cancel(boolean mayInterruptIfRunning) {
        if (done) {
            return false;
        }

        cancelled = true;

        return true;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public boolean isDone() {
        return (done || cancelled);
    }

    @Override
    public Object get() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object get(long timeout, TimeUnit unit) {
        throw new UnsupportedOperationException();
    }
}