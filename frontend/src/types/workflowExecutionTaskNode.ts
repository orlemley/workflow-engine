import type {Node} from "@xyflow/react";
import type {CompiledTaskSummaryDto} from "./compiledTaskSummaryDto";
import type {TaskRunResponse} from "./taskRunResponse";

export type WorkflowExecutionTaskNode = Node<
    {
        compiledTaskSummary: CompiledTaskSummaryDto;
        taskRun?: TaskRunResponse;
    },
    "workflowExecutionTask"
>;