import {Handle, Position, type NodeProps} from "@xyflow/react";
import type {WorkflowExecutionTaskNode} from "../types/workflowExecutionTaskNode.ts";

function WorkflowExecutionNodeView({data, selected}: NodeProps<WorkflowExecutionTaskNode>) {
    const compiledTaskSummary = data.compiledTaskSummary;
    const taskRun = data.taskRun;

    const nodeTypeClass = taskRun ? "workflow-execution-task-node" : "workflow-task-node"
    const statusClass = taskRun ? `status-${taskRun.taskRunStatus.toLowerCase()}` : "status-pending";

    const className = [nodeTypeClass, selected ? "selected" : "", statusClass,]
        .filter(Boolean)
        .join(" ");

    return (
        <div className={className}>
            <Handle
                type="target"
                position={Position.Left}
                isConnectable={false}
            />

            <div
                title={compiledTaskSummary.taskId}
                className="task-node-id"
            >
                <strong>{compiledTaskSummary.taskId}</strong>
            </div>

            <div
                title={`${compiledTaskSummary.taskTypeName} v${compiledTaskSummary.taskTypeVersion}`}
                className="task-node-label"
            >
                {compiledTaskSummary.taskTypeName} v{compiledTaskSummary.taskTypeVersion}
            </div>

            {/* Only Display task run status if the task run data exists
             This should only happen on the workflow run page */}
            {taskRun ? <div>{taskRun.taskRunStatus}</div> : null}

            <Handle
                type="source"
                position={Position.Right}
                isConnectable={false}
            />
        </div>
    );
}

export default WorkflowExecutionNodeView;