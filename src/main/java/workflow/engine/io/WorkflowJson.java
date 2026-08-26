package workflow.engine.io;

import java.util.List;

class WorkflowJson {
    public String id;
    public List<TaskJson> tasks;
    public List<DependencyJson> dependencies;
}