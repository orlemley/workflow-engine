import type {TaskType} from "./taskType.ts";

export type TaskDefinitionDto = {
    id: string;
    type: TaskTypeDto;
    config: Record<string, unknown>;
    retryPolicy: RetryPolicyDto | null;
    condition: TaskConditionDto | null;
    allowSkipped: boolean;
};
