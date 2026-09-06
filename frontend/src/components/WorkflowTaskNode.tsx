import { Handle, Position } from "@xyflow/react";
import type {TaskType} from "../types/taskType.ts";

type WorkflowTaskNodeProps = {
    data: {
        taskType: TaskType;
    };
};

function WorkflowTaskNode({ data }: WorkflowTaskNodeProps) {
    return (
        <div>
            <Handle
                type="target"
                position={Position.Left}
            />

            <div>
                `${data.taskType.name}v${data.taskType.version}`
            </div>

            <Handle
                type="source"
                position={Position.Right}
            />
        </div>
    );
}

export default WorkflowTaskNode;
