import {useEffect, useState} from "react";
import TaskPalette from "../components/TaskPalette.tsx";
import {addEdge, type Connection, type Edge, useEdgesState, useNodesState, type XYPosition} from "@xyflow/react";
import type {TaskTypeResponse} from "../types/taskTypeResponse.ts";
import WorkflowGraph from "../components/WorkflowGraph.tsx";
import type {WorkflowTaskNode} from "../types/workflowTaskNode.ts";
import type {TaskTypeDto} from "../types/taskTypeDto.ts";
import type {TaskDefinitionDto} from "../types/taskDefinitionDto.ts";

function WorkflowPage() {
    const [taskTypeResponses, setTaskTypeResponses] = useState<TaskTypeResponse[]>([]);
    const taskTypes = taskTypeResponses.map((taskTypeResponse) => taskTypeResponse.taskType);

    const [nodes, setNodes, onNodesChange] = useNodesState<WorkflowTaskNode>([]);
    const [edges, setEdges, onEdgesChange] = useEdgesState<Edge>([]);

    const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
    const selectedNode = nodes.find((node) => node.id === selectedTaskId);
    const selectedTask = selectedNode ? selectedNode.data.taskDefinition : null;

    useEffect(() => {
        fetch("/api/task-types")
            .then((taskTypesResponse) => taskTypesResponse.json())
            .then((data) => setTaskTypeResponses(data));
    }, []);

    function handleConnect(connection: Connection) {
        setEdges((currentEdges) =>
            addEdge(connection, currentEdges)
        );
    }

    function handleAddTask(taskType: TaskTypeDto, position: XYPosition) {
        const task: TaskDefinitionDto = {
            id: crypto.randomUUID(),
            type: taskType,
            config: {},
            retryPolicy: null,
            condition: null,
            allowSkipped: false,
        };

        const node: WorkflowTaskNode = {
            id: task.id,
            type: "workflowTask",
            position: position,
            data: {
                taskDefinition: task,
            },
        };

        setNodes((currentNodes) => [...currentNodes, node]);
    }

    function handleSelectTask(taskId: string | null) {
        setSelectedTaskId(taskId);
    }

    // This looks strange but I looked it up and React Flow nodes are supposed to be in an array and not a map, so I have to go through every node
    function handleAllowSkippedChange(allowSkipped: boolean) {
        setNodes((currentNodes) =>
            currentNodes.map((node) => {
                if (node.id !== selectedTaskId) {
                    return node;
                }

                return {
                    ...node,
                    data: {
                        ...node.data,
                        taskDefinition: {
                            ...node.data.taskDefinition,
                            allowSkipped: allowSkipped,
                        },
                    },
                };
            })
        );
    }

    return (
        <div>
            <h1>Workflow</h1>

            <div className="workflow-editor">
                <TaskPalette taskTypes={taskTypes} />

                <div className="workflow-canvas">
                    <WorkflowGraph
                        nodes={nodes}
                        edges={edges}
                        onNodesChange={onNodesChange}
                        onEdgesChange={onEdgesChange}
                        onConnect={handleConnect}
                        onAddTask={handleAddTask}
                        onSelectTask={handleSelectTask}
                    />
                </div>

                <aside>
                    <h2>Task Settings</h2>

                    {selectedTask ? (
                        <div>
                            <p>ID: {selectedTask.id}</p>
                            <p>Type: {selectedTask.type.name}</p>
                            <p>Version: {selectedTask.type.version}</p>

                            <label>
                                <input
                                    type="checkbox"
                                    checked={selectedTask.allowSkipped}
                                    onChange={(event) =>
                                        handleAllowSkippedChange(event.target.checked)
                                    }
                                />
                                Allow skipped dependencies
                            </label>
                        </div>
                    ) : (
                        <p>Select a task to see its settings.</p>
                    )}
                </aside>
            </div>
        </div>
    );
}

export default WorkflowPage;
