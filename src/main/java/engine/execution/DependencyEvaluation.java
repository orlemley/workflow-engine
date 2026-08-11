package engine.execution;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public class DependencyEvaluation {
    private final DependencyDecision dependencyDecision;
    private final Set<String> unfinishedPredecessors;
    private final Set<String> unsuccessfulPredecessors;

    public DependencyEvaluation(DependencyDecision dependencyDecision, Set<String> unfinishedPredecessors, Set<String> unsuccessfulPredecessors) {
        if (dependencyDecision == null) {
            throw new IllegalArgumentException("Dependency decision cannot be null");
        }

        this.dependencyDecision = dependencyDecision;
        this.unfinishedPredecessors = unfinishedPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(unfinishedPredecessors));
        this.unsuccessfulPredecessors = unsuccessfulPredecessors == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(unsuccessfulPredecessors));
    }

    public DependencyDecision getDependencyDecision() {
        return dependencyDecision;
    }

    public Set<String> getUnfinishedPredecessors() {
        return unfinishedPredecessors;
    }

    public Set<String> getUnsuccessfulPredecessors() {
        return unsuccessfulPredecessors;
    }
}