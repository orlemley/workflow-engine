package workflow.engine.support;

import java.time.Instant;

public class RepeatingScheduledTask extends ScheduledTask {
    private final long delayNanoseconds;

    public RepeatingScheduledTask(Runnable task, Instant scheduledRunTime, long delayNanoseconds, long sequence) {
        super(task, scheduledRunTime, sequence);

        this.delayNanoseconds = delayNanoseconds;
    }

    @Override
    public Instant getScheduledRunTime() {
        return super.getScheduledRunTime();
    }

    public long getDelayNanoseconds() {
        return delayNanoseconds;
    }

    @Override
    public void setScheduledRunTime(Instant scheduledRunTime) {
        super.setScheduledRunTime(scheduledRunTime);
    }
}