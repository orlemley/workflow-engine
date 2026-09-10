import {Handle, type NodeProps, Position} from "@xyflow/react";
import type {WorkflowTaskNode} from "../types/workflowTaskNode.ts";

function WorkflowTaskNodeView({data, selected}: NodeProps<WorkflowTaskNode>) {
    const taskDefinition = data.taskDefinition;

    return (
        <div
            className={selected ? "workflow-task-node selected" : "workflow-task-node"}
        >
            <Handle
                type="target"
                position={Position.Left}
            />

            <div
                title={taskDefinition.id}
                className="task-node-id"
            >
                <strong>{taskDefinition.id}</strong>
            </div>

            <div
                title={`${taskDefinition.type.name}v${taskDefinition.type.version}`}
                className="task-node-label"
            >
                {`${taskDefinition.type.name}v${taskDefinition.type.version}`}
            </div>

            <Handle
                type="source"
                position={Position.Right}
            />
        </div>
    );
}

export default WorkflowTaskNodeView;
