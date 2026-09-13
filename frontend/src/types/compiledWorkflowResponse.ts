import type {CompiledTaskSummaryDto} from "./compiledTaskSummaryDto.ts";
import type {DependencyDto} from "./dependencyDto.ts";

export type CompiledWorkflowResponse = {
    compiledWorkflowId: string;
    workflowId: string;
    workflowName: string;
    tasks: CompiledTaskSummaryDto[];
    dependencies: DependencyDto[];
    creationTime: string;
};