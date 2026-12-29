import {
    ReactFlow,
    useReactFlow,
    type Edge,
    type OnConnect,
    type OnEdgesChange,
    type OnNodesChange,
    type OnBeforeDelete,
    type XYPosition,
    Controls,
    Background,
    ConnectionLineType
} from "@xyflow/react";
import "@xyflow/react/dist/style.css";
import type {WorkflowTaskNode} from "../types/workflowTaskNode.ts";
import WorkflowTaskNodeView from "./WorkflowTaskNodeView.tsx";
import type {TaskTypeDto} from "../types/taskTypeDto.ts";

type WorkflowGraphProps = {
    nodes: WorkflowTaskNode[];
    edges: Edge[];
    onNodesChange: OnNodesChange<WorkflowTaskNode>;
    onEdgesChange: OnEdgesChange<Edge>;
    onConnect: OnConnect;
    onAddTask: (taskType: TaskTypeDto, position: XYPosition) => void;
    onSelectTask: (taskId: string | null) => void;
    onNodesDelete: (nodes: WorkflowTaskNode[]) => void;
    onBeforeDelete: OnBeforeDelete<WorkflowTaskNode, Edge>;
    readOnly: boolean;
};

const nodeTypes = {workflowTask: WorkflowTaskNodeView};

function WorkflowGraph({nodes, edges, onNodesChange, onEdgesChange, onConnect, onAddTask, onSelectTask, onNodesDelete, onBeforeDelete, readOnly}: WorkflowGraphProps) {
    const { screenToFlowPosition } = useReactFlow();

    function handleDragOver(event: React.DragEvent<HTMLDivElement>) {
        event.preventDefault();
        event.dataTransfer.dropEffect = "move";
    }

    function handleDrop(event: React.DragEvent<HTMLDivElement>) {
        event.preventDefault();

        if (readOnly) {
            return;
        }

        const rawTaskType = event.dataTransfer.getData("application/workflow-task");

        if (!(rawTaskType)) {
            return;
        }

        const taskType: TaskTypeDto = JSON.parse(rawTaskType);

        const position = screenToFlowPosition({x: event.clientX, y: event.clientY});

        onAddTask(taskType, position);
    }

    return (
        <div className="react-flow">
            <ReactFlow<WorkflowTaskNode>
                nodes={nodes}
                edges={edges}
                nodeTypes={nodeTypes}
                onNodesChange={onNodesChange}
                onEdgesChange={onEdgesChange}
                onConnect={onConnect}
                onDragOver={handleDragOver}
                onDrop={handleDrop}
                onNodeClick={(_event, node) => onSelectTask(node.id)}
                onPaneClick={() => onSelectTask(null)}
                onNodesDelete={onNodesDelete}
                onBeforeDelete={onBeforeDelete}
                nodesDraggable={!(readOnly)}
                nodesConnectable={!(readOnly)}
                edgesReconnectable={!(readOnly)}
                deleteKeyCode={readOnly ? null : ["Backspace", "Delete"]}
                connectionLineType={ConnectionLineType.Straight}
                fitView
            >
                <Background />
                <Controls showInteractive={!(readOnly)} />
            </ReactFlow>
        </div>
    );
}

export default WorkflowGraph;