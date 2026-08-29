package workflow.web.dto.workflow;

public class TaskConditionDto {
    public Object left;
    public String operator;
    public Object right;

    public TaskConditionDto(Object left, String operator, Object right) {
        this.left = left;
        this.operator = operator;
        this.right = right;
    }
}