package workflow.web.dto.workflow;

public class TaskTypeDto {
    public String name;
    public Integer version;

    public TaskTypeDto(String name, Integer version) {
        this.name = name;
        this.version = version;
    }
}