package workflow.engine.execution;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public class DependencyEvaluation {
    private final DependencyDecision dependencyDecision;
    private final Set<String> unfinishedPredecessors;
    private final Set<String> conditionSkippedPredecessors;
    private final Set<String> failureSkippedPredecessors;
    private final Set<String> failedPredecessors;
    private final Set<String> successfulPredecessors;

    public DependencyEvaluation(DependencyDecision dependencyDecision, Set<String> unfinishedPredecessors, Set<String> conditionSkippedPredecessors, Set<String> failureSkippedPredecessors, Set<String> failedPredecessors, Set<String> successfulPredecessors) {
        if (dependencyDecision == null) {
            throw new IllegalArgumentException("Dependency decision cannot be null");
        }

        this.dependencyDecision = dependencyDecision;
        this.unfinishedPredecessors = unfinishedPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(unfinishedPredecessors));
        this.conditionSkippedPredecessors = conditionSkippedPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(conditionSkippedPredecessors));
        this.failureSkippedPredecessors = failureSkippedPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(failureSkippedPredecessors));
        this.failedPredecessors = failedPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(failedPredecessors));
        this.successfulPredecessors = successfulPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(successfulPredecessors));
    }

    public DependencyDecision getDependencyDecision() {
        return dependencyDecision;
    }

    public Set<String> getUnfinishedPredecessors() {
        return unfinishedPredecessors;
    }

    public Set<String> getConditionSkippedPredecessors() {
        return conditionSkippedPredecessors;
    }

    public Set<String> getFailureSkippedPredecessors() {
        return failureSkippedPredecessors;
    }

    public Set<String> getFailedPredecessors() {
        return failedPredecessors;
    }

    public Set<String> getSuccessfulPredecessors() {
        return successfulPredecessors;
    }
}