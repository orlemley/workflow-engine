import type { Node } from "@xyflow/react";
import type { TaskDefinitionDto } from "./taskDefinitionDto";

export type WorkflowTaskNode = Node<{taskDefinition: TaskDefinitionDto}, "workflowTask">;