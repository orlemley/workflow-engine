import type {TaskTypeDto} from "./taskTypeDto.ts";
import type {SchemaDto} from "./schemaDto.ts";

export type TaskTypeResponse = {
    taskType: TaskTypeDto;
    inputSchema: SchemaDto;
    outputSchema: SchemaDto;
};