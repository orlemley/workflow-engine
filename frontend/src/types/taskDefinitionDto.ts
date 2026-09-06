import type {TaskTypeDto} from "./taskTypeDto.ts";
import type {RetryPolicyDto} from "./retryPolicyDto.ts";
import type {TaskConditionDto} from "./taskConditionDto.ts";

export type TaskDefinitionDto = {
    id: string;
    type: TaskTypeDto;
    config: Record<string, unknown>;
    retryPolicy: RetryPolicyDto | null;
    condition: TaskConditionDto | null;
    allowSkipped: boolean;
};
