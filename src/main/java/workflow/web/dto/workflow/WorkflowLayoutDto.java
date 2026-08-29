package workflow.web.dto.workflow;

import java.util.Map;

public class WorkflowLayoutDto {
    public Map<String, TaskLayoutPosition> taskLayoutPositions;

    public WorkflowLayoutDto(Map<String, TaskLayoutPosition> taskLayoutPositions) {
        this.taskLayoutPositions = taskLayoutPositions;
    }
}