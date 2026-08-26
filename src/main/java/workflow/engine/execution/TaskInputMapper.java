package workflow.engine.execution;

import java.util.Map;

public interface TaskInputMapper<I> {
    I map(Map<String, Object> resolvedInput);
}