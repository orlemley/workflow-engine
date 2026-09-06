import {ReactFlow, useReactFlow, type Edge, type OnConnect, type OnEdgesChange, type OnNodesChange, type XYPosition} from "@xyflow/react";
import "@xyflow/react/dist/style.css";
import type {WorkflowTaskNode} from "../types/workflowTaskNode.tsx";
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
};

const nodeTypes = {workflowTask: WorkflowTaskNodeView};

function WorkflowGraph({nodes, edges, onNodesChange, onEdgesChange, onConnect, onAddTask, onSelectTask,}: WorkflowGraphProps) {
    const { screenToFlowPosition } = useReactFlow();

    function handleDragOver(event: React.DragEvent<HTMLDivElement>) {
        event.preventDefault();
        event.dataTransfer.dropEffect = "move";
    }

    function handleDrop(event: React.DragEvent<HTMLDivElement>) {
        event.preventDefault();

        const rawTaskType = event.dataTransfer.getData("application/workflow-task");

        if (!!rawTaskType) {
            return;
        }

        const taskType: TaskTypeDto = JSON.parse(rawTaskType);

        const position = screenToFlowPosition({x: event.clientX, y: event.clientY});

        onAddTask(taskType, position);
    }



    return (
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
            fitView
        >
            <Background />
            <Controls />
        </ReactFlow>
    );
}

export default WorkflowGraph;