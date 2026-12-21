package workflow.web.services.resources;

import org.springframework.stereotype.Service;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import workflow.web.dto.tasktype.SchemaDto;
import workflow.web.dto.tasktype.TaskTypeDto;
import workflow.web.dto.tasktype.TaskTypeResponse;
import workflow.web.mappers.SchemaMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Service
public class TaskTypeService {
    private final TaskRegistry taskRegistry;
    private final SchemaMapper schemaMapper;

    public TaskTypeService(TaskRegistry taskRegistry, SchemaMapper schemaMapper) {
        if (taskRegistry == null) {
            throw new IllegalArgumentException("Task registry cannot be null");
        }

        if (schemaMapper == null) {
            throw new IllegalArgumentException("Schema mapper cannot be null");
        }

        this.taskRegistry = taskRegistry;
        this.schemaMapper = schemaMapper;
    }

    public List<TaskTypeResponse> getTaskTypes() {
        Collection<TaskTypeRegistration<?, ?>> registrations = taskRegistry.getRegistrations();

        List<TaskTypeResponse> taskTypeResponses = new ArrayList<>();

        for (TaskTypeRegistration<?, ?> registration : registrations) {
            TaskType taskType = registration.getType();

            SchemaDto inputSchema = schemaMapper.convertToDto(registration.getInputSchema());
            SchemaDto outputSchema = schemaMapper.convertToDto(registration.getOutputSchema());

            taskTypeResponses.add(
                    new TaskTypeResponse(
                            new TaskTypeDto(taskType.getName(), taskType.getVersion()),
                            inputSchema,
                            outputSchema
                    )
            );
        }

        return taskTypeResponses;
    }
}