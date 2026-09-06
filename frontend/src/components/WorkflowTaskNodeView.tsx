import {Handle, type NodeProps, Position} from "@xyflow/react";
import type {WorkflowTaskNode} from "../types/workflowTaskNode.ts";

function WorkflowTaskNodeView({ data }: NodeProps<WorkflowTaskNode>) {
    const taskDefinition = data.taskDefinition;

    return (
        <div>
            <Handle
                type="target"
                position={Position.Left}
            />

            <div>
                `${taskDefinition.type.name}v${taskDefinition.type.version}`
            </div>

            <Handle
                type="source"
                position={Position.Right}
            />
        </div>
    );
}

export default WorkflowTaskNodeView;
