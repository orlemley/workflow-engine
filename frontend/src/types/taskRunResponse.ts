import type {TaskRunStatus} from "./taskRunStatus.ts";
import type {TaskFailureDto} from "./taskFailureDto.ts";

export type TaskRunResponse = {
    taskId: string;
    taskRunStatus: TaskRunStatus;
    output: Record<string, unknown>;
    taskFailure: TaskFailureDto | null;
    creationTime: string;
    readyTime: string | null;
    startTime: string | null;
    completionTime: string | null;
};