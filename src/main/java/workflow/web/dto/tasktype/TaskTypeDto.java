package workflow.web.dto.tasktype;

public class TaskTypeDto {
    public String name;
    public int version;

    public TaskTypeDto(String name, int version) {
        this.name = name;
        this.version = version;
    }
}