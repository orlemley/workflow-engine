import type {TaskLayoutPosition} from "./taskLayoutPosition.ts";

export type WorkflowLayoutDto = {
    taskLayoutPositions: Record<string, TaskLayoutPosition>;
};
