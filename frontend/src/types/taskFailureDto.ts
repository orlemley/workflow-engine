import type {TaskFailureType} from "./taskFailureType.ts";
import type {TaskFailurePhase} from "./taskFailurePhase.ts";
import type {Retryability} from "./retryability.ts";

export type TaskFailureDto = {
    type: TaskFailureType;
    phase: TaskFailurePhase;
    retryability: Retryability;
    code: string | null;
    message: string | null;
    exception_type: string | null;
    details: Record<string, unknown>;
};