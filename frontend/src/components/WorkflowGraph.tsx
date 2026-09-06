import {ReactFlow, useNodesState, useEdgesState, useReactFlow, addEdge, type Node, type Edge, type Connection} from "@xyflow/react";

import "@xyflow/react/dist/style.css";
import type {TaskType} from "../types/taskType.ts";
import WorkflowTaskNode from "./WorkflowTaskNode.tsx";

function WorkflowGraph() {
    const [nodes, setNodes, onNodesChange] = useNodesState<Node>([]);
    const [edges, setEdges, onEdgesChange] = useEdgesState<Edge>([]);

    const nodeTypes = {workflowTask: WorkflowTaskNode};

    const { screenToFlowPosition } = useReactFlow();

    function handleDragOver(
        event: React.DragEvent<HTMLDivElement>
    ) {
        event.preventDefault();
        event.dataTransfer.dropEffect = "move";
    }

    function handleDrop(
        event: React.DragEvent<HTMLDivElement>
    ) {
        event.preventDefault();

        const rawTaskType =
            event.dataTransfer.getData(
                "application/workflow-task"
            );

        if (!rawTaskType) {
            return;
        }

        const taskType: TaskType =
            JSON.parse(rawTaskType);

        const position = screenToFlowPosition({
            x: event.clientX,
            y: event.clientY
        });

        const newNode = {
            id: crypto.randomUUID(),
            position,
            data: {
                taskType
            }
        };

        setNodes((currentNodes) => [
            ...currentNodes,
            newNode
        ]);
    }

    function handleConnect(connection: Connection) {
        setEdges((currentEdges) =>
            addEdge(connection, currentEdges)
        );
    }

    return (
        <ReactFlow
            nodes={nodes}
            edges={edges}
            nodeTypes={nodeTypes}
            onNodesChange={onNodesChange}
            onEdgesChange={onEdgesChange}
            onDragOver={handleDragOver}
            onDrop={handleDrop}
            onConnect={handleConnect}
        />
    );
}

export default WorkflowGraph;
