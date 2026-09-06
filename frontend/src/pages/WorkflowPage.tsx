import {useEffect, useState} from "react";
import type {TaskTypeDetails} from "../types/taskTypeDetails.ts";
import TaskPalette from "../components/TaskPalette.tsx";
import {addEdge, type Connection, type Edge, type Node, ReactFlow, useEdgesState, useNodesState, useReactFlow} from "@xyflow/react";
import WorkflowTaskNode from "../components/WorkflowTaskNode.tsx";
import type {TaskType} from "../types/taskType.ts";

function WorkflowPage() {
    const [taskTypesDetails, setTaskTypesDetails] = useState<TaskTypeDetails[]>([]);
    const taskTypes = taskTypesDetails.map((details) => details.type);

    const [nodes, setNodes, onNodesChange] = useNodesState<Node>([]);
    const [edges, setEdges, onEdgesChange] = useEdgesState<Edge>([]);
    const nodeTypes = {workflowTask: WorkflowTaskNode};
    const { screenToFlowPosition } = useReactFlow();

    useEffect(() => {
        fetch("/api/task-types")
            .then((response) => response.json())
            .then((data) => setTaskTypesDetails(data));
    }, []);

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
        <div>
            <h1>Workflow</h1>

            <div className="workflow-editor">
                <TaskPalette taskTypes={taskTypes} />

                <div className="workflow-canvas">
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
                </div>
            </div>
        </div>
    );
}

export default WorkflowPage;
