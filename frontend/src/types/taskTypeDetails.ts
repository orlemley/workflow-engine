import type {Schema} from "./schema.ts";
import type {TaskType} from "./taskType.ts";

export type TaskTypeDetails = {
    type: TaskType;
    inputSchema: Schema
    outputSchema: Schema
}
