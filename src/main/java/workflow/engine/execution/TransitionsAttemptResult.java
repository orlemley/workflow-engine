package workflow.engine.execution;

public class TransitionsAttemptResult {
    private final int transitions;
    private final int conflicts;

    public TransitionsAttemptResult(int transitions, int conflicts) {
        if (transitions < 0) {
            throw new IllegalArgumentException("Transitions cannot be less than 0");
        }

        if (conflicts < 0) {
            throw new IllegalArgumentException("Conflicts cannot be less than 0");
        }

        this.transitions = transitions;
        this.conflicts = conflicts;
    }

    public int getTransitions() {
        return transitions;
    }

    public int getConflicts() {
        return conflicts;
    }
}