package workflow.web.controllers;

import workflow.web.dto.tasktype.TaskTypeResponse;
import workflow.web.services.resources.TaskTypeService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/task-types")
public class TaskTypeController {
    private final TaskTypeService taskTypeService;

    public TaskTypeController(TaskTypeService taskTypeService) {
        this.taskTypeService = taskTypeService;
    }

    @GetMapping
    public List<TaskTypeResponse> getTaskTypes() {
        return taskTypeService.getTaskTypes();
    }
}