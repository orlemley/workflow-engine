import {useEffect, useState} from "react";
import TaskPalette from "../components/TaskPalette.tsx";
import {
    addEdge,
    type Connection,
    type Edge,
    ReactFlowProvider,
    useEdgesState,
    useNodesState,
    type XYPosition
} from "@xyflow/react";
import type {TaskTypeResponse} from "../types/taskTypeResponse.ts";
import WorkflowGraph from "../components/WorkflowGraph.tsx";
import type {WorkflowTaskNode} from "../types/workflowTaskNode.ts";
import type {TaskTypeDto} from "../types/taskTypeDto.ts";
import type {TaskDefinitionDto} from "../types/taskDefinitionDto.ts";
import type {RetryPolicyDto} from "../types/retryPolicyDto";
import {useNavigate, useParams} from "react-router-dom";
import type {WorkflowResponse} from "../types/workflowResponse";
import type {TaskConditionDto} from "../types/taskConditionDto";
import type {UpdateWorkflowRequest} from "../types/updateWorkflowRequest";
import type {TaskLayoutPosition} from "../types/taskLayoutPosition";
import type {CreateWorkflowRequest} from "../types/createWorkflowRequest";

function WorkflowPage() {
    const {workflowId} = useParams();
    const navigate = useNavigate();
    const isNewWorkflow = workflowId === undefined;
    const [workflowVersion, setWorkflowVersion] = useState<number | null>(null);
    const [loadedWorkflowId, setLoadedWorkflowId] = useState<string | null>(null);
    const [loadError, setLoadError] = useState<string | null>(null);

    const [workflowName, setWorkflowName] = useState("");

    const [taskTypeResponses, setTaskTypeResponses] = useState<TaskTypeResponse[]>([]);
    const taskTypes = taskTypeResponses.map((taskTypeResponse) => taskTypeResponse.taskType);

    const [nodes, setNodes, onNodesChange] = useNodesState<WorkflowTaskNode>([]);
    const [edges, setEdges, onEdgesChange] = useEdgesState<Edge>([]);

    const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
    const selectedNode = nodes.find((node) => node.id === selectedTaskId);
    const selectedTask = selectedNode ? selectedNode.data.taskDefinition : null;

    // Config text that is currently on screen
    // It's different from the actual saved text in the taskDefinition
    const [configText, setConfigText] = useState("{}");
    const [configError, setConfigError] = useState<string | null>(null);

    // These texts are currently on screen but not saved, just like the config text
    const [conditionLeftText, setConditionLeftText] = useState("");
    const [conditionOperator, setConditionOperator] = useState("equals");
    const [conditionRightText, setConditionRightText] = useState("");
    const [conditionError, setConditionError] = useState<string | null>(null);

    const [saving, setSaving] = useState(false);
    const [saveMessage, setSaveMessage] = useState<string | null>(null);
    const [saveError, setSaveError] = useState<string | null>(null);

    const selectedTaskTypeResponse = taskTypeResponses.find(
        (response) => (
            response.taskType.name === selectedTask?.type.name &&
            response.taskType.version === selectedTask?.type.version
        )
    );

    const configFields = selectedTaskTypeResponse?.inputSchema.fields ?? {};

    useEffect(() => {
        fetch("/api/task-types")
            .then((taskTypesResponse) => taskTypesResponse.json())
            .then((data) => setTaskTypeResponses(data));
    }, []);

    useEffect(() => {
        if (!workflowId) {
            return;
        }

        const controller = new AbortController();

        async function loadWorkflow() {
            try {
                if (!(workflowId)) {
                    throw new Error("Missing Workflow ID")
                }

                const response = await fetch(
                    `/api/workflows/${encodeURIComponent(workflowId)}`,
                    { signal: controller.signal }
                );

                if (!(response.ok)) {
                    throw new Error(`Could not load workflow (${response.status})`);
                }

                const workflow: WorkflowResponse = await response.json();

                const loadedNodes: WorkflowTaskNode[] =
                    workflow.workflowDefinition.taskDefinitionDtos.map(
                        (task, index) => {
                            const savedPosition = workflow.workflowLayout?.taskLayoutPositions[task.id];

                            return {
                                id: task.id,
                                type: "workflowTask",
                                position: savedPosition ? {x: savedPosition.xPosition, y: savedPosition.yPosition,} : { x: index * 220, y: 100 },
                                data: {
                                    taskDefinition: task,
                                },
                            };
                        }
                    );

                const loadedEdges: Edge[] =
                    workflow.workflowDefinition.dependencyDtos.map(
                        (dependency, index) => (
                            {
                                id: `dependency-${index}`,
                                source: dependency.from,
                                target: dependency.to,
                            }
                        )
                    );

                if (controller.signal.aborted) {
                    return;
                }

                setWorkflowName(workflow.name);
                setWorkflowVersion(workflow.version);
                setSaveMessage(null);
                setSaveError(null);
                setNodes(loadedNodes);
                setEdges(loadedEdges);
                setSelectedTaskId(null);
                setLoadError(null);
                setLoadedWorkflowId(workflow.id);
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setLoadError(error instanceof Error ? error.message : "Could not load workflow");
                }
            }
        }

        void loadWorkflow();

        return () => controller.abort();
    }, [workflowId, setNodes, setEdges]);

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
        const node = nodes.find((node) => node.id === taskId);
        const task: TaskDefinitionDto | null = node?.data.taskDefinition ?? null;

        setSelectedTaskId(taskId);
        setConfigText(JSON.stringify(task?.config ?? {}, null, 2));
        setConfigError(null);

        const condition = task?.condition;

        setConditionLeftText(condition ? JSON.stringify(condition.left) : "");
        setConditionOperator(condition?.operator ?? "equals");
        setConditionRightText(condition ? JSON.stringify(condition.right) : "");
        setConditionError(null);
    }

    // This looks strange but I looked it up and React Flow nodes are supposed to be in an array and not a map, so I have to go through every node
    function handleAllowSkippedChange(allowSkipped: boolean) {
        setNodes((currentNodes) => currentNodes.map(
            (node) => {
                if (node.id !== selectedTaskId) {
                    return node;
                }

                return {
                    ...node,
                    data: {
                        ...node.data,
                        taskDefinition: {
                            ...node.data.taskDefinition,
                            allowSkipped: allowSkipped
                        }
                    }
                };
            }
        ));
    }

    function handleRetryPolicyChange(changes: Partial<RetryPolicyDto>) {
        setNodes((currentNodes) => currentNodes.map(
            (node) => {
                if (node.id !== selectedTaskId) {
                    return node;
                }

                // I will try to use ?? instead of ? for null defaults from now on
                const currentPolicy = node.data.taskDefinition.retryPolicy ?? {
                    strategy: "none",
                    maxAttempts: 1,
                    initialDelayMs: 0,
                };

                return {
                    ...node,
                    data: {
                        ...node.data,
                        taskDefinition: {
                            ...node.data.taskDefinition,
                            retryPolicy: {
                                ...currentPolicy,
                                ...changes
                            }
                        }
                    }
                };
            }
        ));
    }

    function parseConditionValue(text: string): string | number | boolean {
        const value: unknown = JSON.parse(text);

        if (
            typeof value === "string"
            || typeof value === "boolean"
            || (typeof value === "number" && Number.isFinite(value))
        ) {
            return value;
        }

        throw new Error("Use a JSON string, number, or boolean for each value.");
    }

    function handleApplyCondition() {
        if (!selectedTaskId) {
            return;
        }

        try {
            const left = parseConditionValue(conditionLeftText);
            const right = parseConditionValue(conditionRightText);

            updateSelectedTaskCondition(
                {
                    left: left,
                    operator: conditionOperator,
                    right: right,
                }
            );

            setConditionError(null);
        } catch (error) {
            if (error instanceof SyntaxError) {
                setConditionError("Enter valid JSON values. Strings need double quotes.");
            } else if (error instanceof Error) {
                setConditionError(error.message);
            } else {
                setConditionError("Could not apply condition.")
            }
        }
    }

    function handleRemoveCondition() {
        updateSelectedTaskCondition(null);
        setConditionLeftText("");
        setConditionOperator("equals");
        setConditionRightText("");
        setConditionError(null);
    }

    function handleApplyConfig() {
        if (!(selectedTaskId)) {
            return;
        }

        try {
            const config: unknown = JSON.parse(configText);

            if (
                typeof config !== "object"
                || config === null
                || Array.isArray(config)
            ) {
                setConfigError("Configuration must be a JSON object.");
                return;
            }

            const typedConfig = config as Record<string, unknown>;

            setNodes((currentNodes) => currentNodes.map(
                (node) => {
                    if (node.id !== selectedTaskId) {
                        return node;
                    }

                    return {
                        ...node,
                        data: {
                            ...node.data,
                            taskDefinition: {
                                ...node.data.taskDefinition,
                                config: typedConfig,
                            },
                        },
                    };
                }
            ));

            setConfigError(null);
        } catch {
            setConfigError('Invalid JSON. Check commas, braces, and double quotes.');
        }
    }

    function updateSelectedTaskCondition(condition: TaskConditionDto | null) {
        setNodes((currentNodes) => currentNodes.map(
            (node) => {
                if (node.id !== selectedTaskId) {
                    return node;
                }

                return {
                    ...node,
                    data: {
                        ...node.data,
                        taskDefinition: {
                            ...node.data.taskDefinition,
                            condition: condition,
                        },
                    },
                };
            }
        ));
    }

    function handleDeleteSelectedTask() {
        if (!selectedTaskId) {
            return;
        }

        setNodes((currentNodes) => currentNodes.filter(
            (node) => node.id !== selectedTaskId
        ));

        setEdges((currentEdges) => currentEdges.filter(
                (edge) => (edge.source !== selectedTaskId && edge.target !== selectedTaskId)
        ));

        handleSelectTask(null);
    }

    function handleNodesDelete(deletedNodes: WorkflowTaskNode[]) {
        const selectedTaskWasDeleted = deletedNodes.some(
            (node) => node.id === selectedTaskId
        );

        if (selectedTaskWasDeleted) {
            handleSelectTask(null);
        }
    }

    async function handleSaveWorkflow() {
        if (saving) {
            return;
        }

        if (
            !isNewWorkflow && (loadedWorkflowId !== workflowId || workflowVersion === null)
        ) {
            return;
        }

        setSaveMessage(null);
        setSaveError(null);

        if (!workflowName.trim() || workflowName.length > 200) {
            setSaveError("Enter a workflow name between 1 and 200 characters.");
            return;
        }

        const taskLayoutPositions: Record<string, TaskLayoutPosition> = {};

        for (const node of nodes) {
            taskLayoutPositions[node.id] = {
                xPosition: node.position.x,
                yPosition: node.position.y,
            };
        }

        const workflowData: CreateWorkflowRequest = {
            name: workflowName,
            workflowDefinition: {
                taskDefinitionDtos: nodes.map(
                    (node) => node.data.taskDefinition
                ),
                dependencyDtos: edges.map((edge) => (
                    {
                        from: edge.source,
                        to: edge.target,
                    }
                )),
            },
            workflowLayout: {
                taskLayoutPositions: taskLayoutPositions,
            },
        };

        let url: string;
        let method: string;
        let request: CreateWorkflowRequest | UpdateWorkflowRequest;

        if (isNewWorkflow) {
            url = "/api/workflows";
            method = "POST";
            request = workflowData;
        } else {
            if (!workflowId || workflowVersion === null) {
                return;
            }

            url = `/api/workflows/${encodeURIComponent(workflowId)}`;
            method = "PUT";
            request = {
                ...workflowData,
                expectedVersion: workflowVersion,
            };
        }

        setSaving(true);

        try {
            const response = await fetch(
                url,
                {
                    method: method,
                    headers: {
                        "Content-Type": "application/json",
                    },
                    body: JSON.stringify(request),
                }
            );

            if (!(response.ok)) {
                throw new Error(`Could not save workflow (${response.status}).`);
            }

            const savedWorkflow: WorkflowResponse = await response.json();

            if (isNewWorkflow) {
                navigate(`/workflows/${encodeURIComponent(savedWorkflow.id)}`, {replace: true});
            } else {
                setWorkflowVersion(savedWorkflow.version);
                setSaveMessage("Workflow snapshot saved successfully.");
            }
        } catch (error) {
            setSaveError(error instanceof Error ? error.message : "Could not save workflow.");
        } finally {
            setSaving(false);
        }
    }

    if (loadError) {
        return <p role="alert">{loadError}</p>;
    }

    if (!(isNewWorkflow) && loadedWorkflowId !== workflowId) {
        return <p>Loading workflow...</p>;
    }

    return (
        <div>
            <label>
                Workflow name
                <input
                    type="text"
                    value={workflowName}
                    maxLength={200}
                    onChange={(event) => setWorkflowName(event.target.value)}
                />
            </label>

            <p>Apply configuration and condition edits before saving.</p>

            <button
                type="button"
                onClick={handleSaveWorkflow}
                disabled={saving || (!(isNewWorkflow) && workflowVersion === null)}
            >
                {saving ? "Saving..." : "Save"}
            </button>

            {saveError ? <p role="alert">{saveError}</p> : null}
            {saveMessage ? <p role="status">{saveMessage}</p> : null}

            <div className="workflow-editor">
                <TaskPalette taskTypes={taskTypes} />

                <div className="workflow-canvas">
                    <ReactFlowProvider>
                        <WorkflowGraph
                            nodes={nodes}
                            edges={edges}
                            onNodesChange={onNodesChange}
                            onEdgesChange={onEdgesChange}
                            onConnect={handleConnect}
                            onAddTask={handleAddTask}
                            onSelectTask={handleSelectTask}
                            onNodesDelete={handleNodesDelete}
                        />
                    </ReactFlowProvider>
                </div>

                <aside>
                    <h2>Task Settings</h2>

                    {selectedTask ? (
                        <div>
                            <p>ID: {selectedTask.id}</p>
                            <p>Type: {selectedTask.type.name}</p>
                            <p>Version: {selectedTask.type.version}</p>

                            <fieldset>
                                <legend>Configuration</legend>

                                <p>Input fields from the task schema:</p>

                                <ul>
                                    {Object.entries(configFields).map(
                                        ([name, schema]) => (
                                            <li key={name}>
                                                <code>{name}</code>: {schema.type} {schema.nullable ? " (allows null)" : ""}
                                            </li>
                                        )
                                    )}
                                </ul>

                                <label>
                                    Configuration JSON
                                    <textarea
                                        rows={12}
                                        value={configText}
                                        onChange={(event) => {
                                            setConfigText(event.target.value);
                                            setConfigError(null);
                                        }}
                                    />
                                </label>

                                <p>Apply your changes before selecting another task.</p>

                                <button type="button" onClick={handleApplyConfig}>
                                    Apply configuration
                                </button>

                                {configError ? <p role="alert">{configError}</p> : null}
                            </fieldset>

                            <fieldset>
                                <legend>Retry Policy</legend>

                                <label>
                                    Strategy
                                    <select
                                        value={selectedTask.retryPolicy?.strategy ?? "none"}
                                        onChange={(event) => handleRetryPolicyChange({strategy: event.target.value})}
                                    >
                                        <option value="none">None</option>
                                        <option value="fixed-delay">Fixed delay</option>
                                        <option value="exponential-backoff">Exponential backoff</option>
                                    </select>
                                </label>

                                <label>
                                    Maximum attempts
                                    <input
                                        type="number"
                                        min={1}
                                        step={1}
                                        value={selectedTask.retryPolicy?.maxAttempts ?? 1}
                                        onChange={(event) => {
                                            const value = event.target.valueAsNumber;

                                            if (Number.isInteger(value) && value >= 1) {
                                                handleRetryPolicyChange({maxAttempts: value});
                                            }
                                        }}
                                    />
                                </label>

                                <label>
                                    Initial delay (milliseconds)
                                    <input
                                        type="number"
                                        min={0}
                                        step={1}
                                        value={selectedTask.retryPolicy?.initialDelayMs ?? 0}
                                        onChange={(event) => {
                                            const value = event.target.valueAsNumber;

                                            if (Number.isSafeInteger(value) && value >= 0) {
                                                handleRetryPolicyChange({initialDelayMs: value});
                                            }
                                        }}
                                    />
                                </label>
                            </fieldset>

                            <fieldset>
                                <legend>Condition</legend>

                                <p>{selectedTask.condition ? "This task has an applied condition." : "This task has no condition."}</p>

                                <label>
                                    Left value (JSON)
                                    <input
                                        type="text"
                                        value={conditionLeftText}
                                        onChange={(event) => setConditionLeftText(event.target.value)}
                                    />
                                </label>

                                <label>
                                    Operator
                                    <select
                                        value={conditionOperator}
                                        onChange={(event) => setConditionOperator(event.target.value)}
                                    >
                                        <option value="equals">Equals</option>
                                        <option value="not-equals">Does not equal</option>
                                        <option value="greater-than">Greater than</option>
                                        <option value="greater-than-or-equal">Greater than or equal</option>
                                        <option value="less-than">Less than</option>
                                        <option value="less-than-or-equal">Less than or equal</option>
                                    </select>
                                </label>

                                <label>
                                    Right value (JSON)
                                    <input
                                        type="text"
                                        value={conditionRightText}
                                        onChange={(event) => setConditionRightText(event.target.value)}
                                    />
                                </label>

                                <p>Apply changes before selecting another task.</p>

                                <button type="button" onClick={handleApplyCondition}>Apply condition</button>

                                <button type="button" onClick={handleRemoveCondition}>Remove condition</button>

                                {conditionError ? <p role="alert">{conditionError}</p> : null}
                            </fieldset>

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

                            <button type="button" onClick={handleDeleteSelectedTask}>
                                Delete task
                            </button>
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
