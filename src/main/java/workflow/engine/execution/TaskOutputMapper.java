package workflow.engine.execution;

import java.util.Map;

public interface TaskOutputMapper<O> {
    Map<String, Object> map(O output);
}