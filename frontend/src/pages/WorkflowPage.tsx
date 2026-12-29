import {useEffect, useState, useRef} from "react";
import TaskPalette from "../components/TaskPalette.tsx";
import {
    addEdge,
    type Connection,
    type Edge, type NodeChange,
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
import {Link, useNavigate, useParams, useBlocker} from "react-router-dom";
import type {WorkflowResponse} from "../types/workflowResponse";
import type {TaskConditionDto} from "../types/taskConditionDto";
import type {UpdateWorkflowRequest} from "../types/updateWorkflowRequest";
import type {TaskLayoutPosition} from "../types/taskLayoutPosition";
import type {CreateWorkflowRequest} from "../types/createWorkflowRequest";
import type {CompiledWorkflowResponse} from "../types/compiledWorkflowResponse";
import type {OutputReferenceDestination} from "../types/outputReferenceDestination.ts";
import OutputReferencePicker from "../components/OutputReferencePicker.tsx";
import {OutputReferenceCollector} from "../utils/outputReferenceCollector.ts";
import {getApiErrorResponse} from "../utils/errorHandling.ts";
import {validFormatIdentifier} from "../utils/identifiers.ts";
import {apiFetch} from "../lib/api/wrapper.ts";
import type {PendingWorkflowSave} from "../types/pendingWorkflowSave.ts";
import {PermissionsModal} from "../components/PermissionsModal.tsx";
import {WORKFLOW_ROLES} from "../types/roles/workflowroles/workflowRole.ts";
import {useAuth} from "../contexts/auth/AuthProvider.tsx";
import {getWorkflowDraftKey, readWorkflowDraft, workflowDraftMatchesVersion} from "../utils/workflowDraftStorage.ts";

const referenceCollector = new OutputReferenceCollector();

function createInferredEdges(nodes: WorkflowTaskNode[], explicitEdges: Edge[]): Edge[] {
    const taskIds = new Set(nodes.map((node) => node.id));
    const explicitDependencies = new Set(explicitEdges.map((edge) => JSON.stringify([edge.source, edge.target])));
    const inferredEdges = new Map<string, Edge>();

    for (const node of nodes) {
        const task = node.data.taskDefinition;

        const outputReferences = referenceCollector.collect([task.config, task.condition?.left, task.condition?.right,]);

        for (const outputReference of outputReferences) {
            const referencedTaskId = outputReference.taskId;
            const currentTaskId = node.id;

            if (!(taskIds.has(referencedTaskId)) || referencedTaskId === currentTaskId) {
                continue;
            }

            const key = JSON.stringify([referencedTaskId, currentTaskId]);

            // I am going to make inferred ones look different from explicit ones, so this is important in order to not render a dependency as both explicit and inferred
            if (explicitDependencies.has(key)) {
                continue;
            }

            inferredEdges.set(
                key,
                {
                    id: `inferred:${key}`,
                    source: referencedTaskId,
                    target: currentTaskId,
                    type: "straight",
                    style: {
                        strokeDasharray: "6 4"
                    },
                    selectable: false,
                    deletable: false,
                    reconnectable: false,
                    data: {
                        inferred: true
                    }
                }
            );
        }
    }

    return Array.from(inferredEdges.values());
}

function getWorkflowSnapshot(name: string, nodes: WorkflowTaskNode[], edges: Edge[]): string {
    return JSON.stringify(
        {
            name: name,
            tasks: nodes.map((node) => (
                {
                    id: node.id,
                    taskDefinition: node.data.taskDefinition,
                    position: node.position,
                }
            )).sort((a, b) => a.id.localeCompare(b.id)),
            dependencies: edges.map((edge) => (
                {
                    from: edge.source,
                    to: edge.target,
                }
            )).sort((a, b) => (
                a.from.localeCompare(b.from)
                || a.to.localeCompare(b.to)
            )),
        }
    );
}

function createTaskId(taskType: TaskTypeDto, nodes: WorkflowTaskNode[]): string {
    const baseName = taskType.name
        .replace(/\./g, "_")
        .replace(/[^a-zA-Z0-9_]/g, "_")
        .toLowerCase();

    const existingTaskIds = new Set(nodes.map((node) => node.id));

    let number = 1;
    let taskId = `${baseName}_${number}`;

    while (existingTaskIds.has(taskId)) {
        number++;
        taskId = `${baseName}_${number}`;
    }

    return taskId;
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

function WorkflowPage() {
    const {workflowId} = useParams();
    const navigate = useNavigate();
    const isNewWorkflow = workflowId === undefined;

    const [taskTypesLoading, setTaskTypesLoading] = useState(true);
    const [taskTypesError, setTaskTypesError] = useState<string | null>(null);
    const [taskTypesRefreshNumber, setTaskTypesRefreshNumber] = useState(0);

    const [workflowVersion, setWorkflowVersion] = useState<number | null>(null);
    const [loadedWorkflowId, setLoadedWorkflowId] = useState<string | null>(null);
    const [loadError, setLoadError] = useState<string | null>(null);

    const [workflowName, setWorkflowName] = useState("");

    const [archiveTime, setArchiveTime] = useState<string | null>(null);
    const isArchived = archiveTime !== null;

    const [taskTypeResponses, setTaskTypeResponses] = useState<TaskTypeResponse[]>([]);
    const taskTypes = taskTypeResponses.map((taskTypeResponse) => taskTypeResponse.taskType);

    const [nodes, setNodes, onNodesChange] = useNodesState<WorkflowTaskNode>([]);
    const [edges, setEdges, onEdgesChange] = useEdgesState<Edge>([]);

    const inferredEdges = createInferredEdges(nodes, edges);
    const displayEdges = [...edges, ...inferredEdges];

    const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
    const selectedNode = nodes.find((node) => node.id === selectedTaskId);
    const selectedTask = selectedNode ? selectedNode.data.taskDefinition : null;

    const [taskIdText, setTaskIdText] = useState("");
    const [taskIdError, setTaskIdError] = useState<string | null>(null);

    // Config text that is currently on screen
    // It's different from the actual saved text in the taskDefinition
    const [configText, setConfigText] = useState("{}");
    const [configError, setConfigError] = useState<string | null>(null);

    // These texts are currently on screen but not saved, just like the config text
    const [conditionLeftText, setConditionLeftText] = useState("");
    const [conditionOperator, setConditionOperator] = useState("equals");
    const [conditionRightText, setConditionRightText] = useState("");
    const [conditionError, setConditionError] = useState<string | null>(null);

    const [configDraftChanged, setConfigDraftChanged] = useState(false);
    const [conditionDraftChanged, setConditionDraftChanged] = useState(false);
    const hasUnappliedChanges = configDraftChanged || conditionDraftChanged;

    const [savedSnapshot, setSavedSnapshot] = useState(() => getWorkflowSnapshot("", [], []));
    const currentSnapshot = getWorkflowSnapshot(workflowName, nodes, edges);
    const editorReady = isNewWorkflow || loadedWorkflowId === workflowId;
    const hasUnsavedChanges = editorReady && currentSnapshot !== savedSnapshot;
    const needsLeaveWarning = hasUnappliedChanges || hasUnsavedChanges;

    const [taskSettingsCollapsed, setTaskSettingsCollapsed] = useState(false);

    const allowedNavigationPath = useRef<string | null>(null);

    const blocker = useBlocker(({nextLocation}) => {
        if (nextLocation.pathname === allowedNavigationPath.current) {
            return false;
        }

        return needsLeaveWarning || saving || archiving;
    });

    const [archiving, setArchiving] = useState(false);
    const [archiveError, setArchiveError] = useState<string | null>(null);

    const [saving, setSaving] = useState(false);
    const [saveMessage, setSaveMessage] = useState<string | null>(null);
    const [saveError, setSaveError] = useState<string | null>(null);
    const [pendingRecovery, setPendingRecovery] = useState<PendingWorkflowSave | null>(null);
    const [draftError, setDraftError] = useState<string | null>(null);
    const [draftConflict, setDraftConflict] = useState(false);
    const [workflowRefreshNumber, setWorkflowRefreshNumber] = useState(0);
    const ignoredDraftKey = useRef<string | null>(null);

    const [compiling, setCompiling] = useState(false);
    const [compileError, setCompileError] = useState<string | null>(null);
    const [lastCompiledWorkflowId, setLastCompiledWorkflowId] = useState<string | null>(null);

    const selectedTaskTypeResponse = taskTypeResponses.find(
        (response) => (
            response.taskType.name === selectedTask?.type.name &&
            response.taskType.version === selectedTask?.type.version
        )
    );

    const configFields = selectedTaskTypeResponse?.inputSchema.fields ?? {};

    const [outputReferenceDestination, setOutputReferenceDestination] = useState<OutputReferenceDestination | null>(null);

    const configTextareaRef = useRef<HTMLTextAreaElement>(null);
    const configSelection = useRef({start: 0, end: 0});
    const [configReferenceMode, setConfigReferenceMode] = useState<"jsonValue" | "insideString">("jsonValue");

    const [permissionsModalOpen, setPermissionsModalOpen] = useState(false);

    const {applicationMode, currentUser, authenticated} = useAuth();
    const currentUserId = currentUser?.userId;
    const draftStorageKey = currentUserId ? getWorkflowDraftKey(currentUserId, workflowId) : null;

    // Adds event listener if it's not safe to leave
    // Cleanup removes it at every update and then doesn't set another one if it's not needed
    useEffect(() => {
        if (!needsLeaveWarning && !saving && !archiving) {
            return;
        }

        function handleBeforeUnload(event: BeforeUnloadEvent) {
            event.preventDefault();
            event.returnValue = "";
        }

        window.addEventListener("beforeunload", handleBeforeUnload);

        return () => (window.removeEventListener("beforeunload", handleBeforeUnload));
    }, [needsLeaveWarning, saving, archiving]);

    useEffect(() => {
        const controller = new AbortController();

        async function loadTaskTypes() {
            setTaskTypesLoading(true);
            setTaskTypesError(null);

            try {
                const response = await apiFetch(
                    "/api/task-types",
                    {signal: controller.signal}
                );

                if (!(response.ok)) {
                    throw new Error(`Could not load task types (${response.status}).`);
                }

                const data: TaskTypeResponse[] = await response.json();

                if (!(controller.signal.aborted)) {
                    setTaskTypeResponses(data);
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setTaskTypesError(error instanceof Error ? error.message : "Could not load task types.");
                }
            } finally {
                if (!(controller.signal.aborted)) {
                    setTaskTypesLoading(false);
                }
            }
        }

        void loadTaskTypes();

        return () => controller.abort();
    }, [taskTypesRefreshNumber]);

    useEffect(() => {
        if (!(currentUserId) || authenticated !== "authenticated") {
            return;
        }

        const controller = new AbortController();

        function offerDraftRecovery(version: number | null) {
            if (!(currentUserId)) {
                return;
            }

            if (ignoredDraftKey.current === getWorkflowDraftKey(currentUserId, workflowId)) {
                return;
            }

            try {
                const draft = readWorkflowDraft(sessionStorage, currentUserId, workflowId);

                if (draft !== null) {
                    setPendingRecovery(draft);
                    setDraftConflict(!workflowDraftMatchesVersion(draft, version));
                }
            } catch (error) {
                setDraftError(error instanceof Error ? error.message : "Could not read workflow draft.");
            }
        }

        async function loadWorkflow() {
            try {
                if (!(workflowId)) {
                    offerDraftRecovery(null);
                    return;
                }

                const response = await apiFetch(
                    `/api/workflows/${encodeURIComponent(workflowId)}`,
                    {signal: controller.signal}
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
                                type: "straight"
                            }
                        )
                    );

                if (controller.signal.aborted) {
                    return;
                }

                setWorkflowName(workflow.name);
                setWorkflowVersion(workflow.version);
                setArchiveTime(workflow.archiveTime);
                setSaveMessage(null);
                setSaveError(null);
                setNodes(loadedNodes);
                setEdges(loadedEdges);
                setSelectedTaskId(null);
                setLoadError(null);
                setLoadedWorkflowId(workflow.id);
                setSavedSnapshot(getWorkflowSnapshot(workflow.name, loadedNodes, loadedEdges));
                offerDraftRecovery(workflow.version);
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setLoadError(error instanceof Error ? error.message : "Could not load workflow");
                }
            }
        }

        void loadWorkflow();

        return () => controller.abort();
    }, [workflowId, currentUserId, authenticated, workflowRefreshNumber, setNodes, setEdges]);

    function handleRestoreDraft() {
        if (!(pendingRecovery) || draftConflict || draftError || isArchived) {
            return;
        }

        // Keep the draft's original version so another user's save still causes a conflict.
        setWorkflowVersion(pendingRecovery.workflowVersion);
        setWorkflowName(pendingRecovery.workflowName);
        setNodes(pendingRecovery.nodes);
        setEdges(pendingRecovery.edges);
        setSavedSnapshot(pendingRecovery.savedSnapshot);
        setPendingRecovery(null);
    }

    function handleDownloadDraft() {
        try {
            const json = pendingRecovery ? JSON.stringify(pendingRecovery, null, 2)
                : draftStorageKey ? sessionStorage.getItem(draftStorageKey) : null;

            if (json === null) {
                throw new Error("No workflow draft is available to download.");
            }

            const url = URL.createObjectURL(new Blob([json], {type: "application/json"}));
            const link = document.createElement("a");
            link.href = url;
            link.download = `workflow-draft-${workflowId ?? "new"}.json`;
            document.body.appendChild(link);
            link.click();
            link.remove();
            setTimeout(() => URL.revokeObjectURL(url), 0);
        } catch (error) {
            setDraftError(error instanceof Error ? error.message : "Could not download workflow draft.");
        }
    }

    function handleDiscardDraft() {
        try {
            if (draftStorageKey !== null) {
                sessionStorage.removeItem(draftStorageKey);
            }
        } catch {
            setSaveMessage("The draft could not be removed from browser storage. It will be ignored until you leave this page.");
        }

        ignoredDraftKey.current = draftStorageKey;
        setPendingRecovery(null);
        setDraftError(null);
        setDraftConflict(false);
        setSaveError(null);

        if (workflowId) {
            setLoadedWorkflowId(null);
            setWorkflowRefreshNumber(value => value + 1);
        }
    }

    // Small useEffect just to clear the save message when it becomes stale
    // This could be done by clearing it in all the places where hasUnsavedChanges or hasUnappliedChanges is set to true,
    // but doing it with this useEffect makes the save message depend directly on those which I think is way better even if its technically sub optimal as far as not having another useEffect goes
    useEffect(() => {
        if (hasUnsavedChanges || hasUnappliedChanges) {
            setSaveMessage(null);
        }
    }, [hasUnsavedChanges, hasUnappliedChanges]);

    function handleConnect(connection: Connection) {
        if (saving || archiving || isArchived) {
            return;
        }

        setEdges((currentEdges) => addEdge(
            {
                ...connection,
                type: 'straight'
            },
            currentEdges
        ));
    }

    function handleAddTask(taskType: TaskTypeDto, position: XYPosition) {
        if (saving || archiving || isArchived) {
            return;
        }

        const task: TaskDefinitionDto = {
            id: createTaskId(taskType, nodes),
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
        if (taskId === selectedTaskId) {
            return;
        }

        if (hasUnappliedChanges) {
            window.alert("Apply or discard your task edits before changing selection.");

            return;
        }

        selectTask(taskId);
    }

    /* handleNodesChange does not handle selection changes, so their effects on nodes must be handled in onSelectTask */
    function selectTask(taskId: string | null) {
        const node = nodes.find((node) => node.id === taskId);
        const task: TaskDefinitionDto | null = node?.data.taskDefinition ?? null;

        setSelectedTaskId(taskId);

        setTaskIdText(task?.id ?? "");
        setTaskIdError(null);

        setNodes((currentNodes) => currentNodes.map(
            (node) => (
                {
                    ...node,
                    selected: node.id === taskId,
                }
            )
        ));

        setConfigText(JSON.stringify(task?.config ?? {}, null, 2));
        setConfigError(null);

        const condition = task?.condition;

        setConditionLeftText(condition ? JSON.stringify(condition.left) : "");
        setConditionOperator(condition?.operator ?? "equals");
        setConditionRightText(condition ? JSON.stringify(condition.right) : "");
        setConditionError(null);

        setConfigDraftChanged(false);
        setConditionDraftChanged(false);

        setOutputReferenceDestination(null)
    }

    function handleApplyTaskId() {
        if (saving || archiving || isArchived || !(selectedTaskId)) {
            return;
        }

        if (hasUnappliedChanges) {
            setTaskIdError("Apply or discard your task edits before changing the task ID.");

            return;
        }

        const oldTaskId = selectedTaskId;
        const newTaskId = taskIdText.trim();

        if (!(newTaskId)) {
            setTaskIdError("Task ID cannot be blank.");

            return;
        }

        if (!(validFormatIdentifier.test(newTaskId))) {
            setTaskIdError("Task ID can only contain letters, numbers, underscores, and hyphens.");

            return;
        }

        if (newTaskId === oldTaskId) {
            setTaskIdError(null);

            return;
        }

        const duplicateTaskIdExists = nodes.some((node) => node.id === newTaskId);

        if (duplicateTaskIdExists) {
            setTaskIdError(`A task with ID "${newTaskId}" already exists.`);

            return;
        }

        // Output references should always be strings, so if any output reference exists it will be transformed and all strings will be visited recursively
        // Everything else is just returned how it already was, and strings only have the output reference pattern replaced
        setNodes((currentNodes) => currentNodes.map(
            (node) => {
                const taskDefinition = node.data.taskDefinition;

                const renamedTaskDefinition: TaskDefinitionDto = {
                    ...taskDefinition,
                    id: node.id === oldTaskId ? newTaskId : taskDefinition.id,
                    config: renameTaskReferences(taskDefinition.config, oldTaskId, newTaskId) as TaskDefinitionDto["config"],
                    condition: taskDefinition.condition ? {
                        ...taskDefinition.condition,
                        left: renameTaskReferences(taskDefinition.condition.left, oldTaskId, newTaskId) as TaskConditionDto["left"],
                        right: renameTaskReferences(taskDefinition.condition.right, oldTaskId, newTaskId) as TaskConditionDto["right"]
                    } : null
                };

                return {
                    ...node,
                    id: node.id === oldTaskId ? newTaskId : node.id,
                    data: {
                        ...node.data,
                        taskDefinition: renamedTaskDefinition
                    }
                };
            }
        ));

        setEdges((currentEdges) => currentEdges.map(
            (edge) => (
                {
                    ...edge,
                    source: edge.source === oldTaskId ? newTaskId : edge.source,
                    target: edge.target === oldTaskId ? newTaskId : edge.target,
                }
            )
        ));

        setSelectedTaskId(newTaskId);
        setTaskIdText(newTaskId);
        setTaskIdError(null);
    }

    function renameTaskReferences(value: unknown, oldTaskId: string, newTaskId: string): unknown {
        if (typeof value === "string") {
            const escapedOldTaskId = oldTaskId.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");

            const pattern = new RegExp(`(\\{\\{\\s*)${escapedOldTaskId}(\\.([A-Za-z0-9_-]+)\\s*\\}\\})`, "g");

            return value.replace(pattern, `$1${newTaskId}$2`);
        }

        if (Array.isArray(value)) {
            return value.map((element) => renameTaskReferences(element, oldTaskId, newTaskId));
        }

        if (value !== null && typeof value === "object") {
            return Object.fromEntries(
                Object.entries(value).map(
                    ([key, nestedValue]) => [key, renameTaskReferences(nestedValue, oldTaskId, newTaskId)]
                )
            );
        }

        return value;
    }

    // This looks strange but I looked it up and React Flow nodes are supposed to be in an array and not a map, so I have to go through every node
    function handleAllowSkippedChange(allowSkipped: boolean) {
        if (saving || archiving || isArchived) {
            return;
        }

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
        if (saving || archiving || isArchived) {
            return;
        }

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

            setConditionDraftChanged(false);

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
        setConditionDraftChanged(false);
    }

    function handleApplyConfig() {
        if (saving || archiving || isArchived || !(selectedTaskId)) {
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

            setConfigDraftChanged(false);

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
        if (saving || archiving || isArchived || !(selectedTaskId)) {
            return;
        }

        if (hasUnappliedChanges) {
            window.alert("Apply or discard your task edits before deleting.");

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

    /* handleNodesChange does not handle selection changes, so their effects on nodes must be handled in onSelectTask */
    function handleNodesChange(changes: NodeChange<WorkflowTaskNode>[]) {
        const changesWithoutSelection = changes.filter(
            (change) => change.type !== "select"
        );

        onNodesChange(changesWithoutSelection);
    }

    function handleNodesDelete(deletedNodes: WorkflowTaskNode[]) {
        const selectedTaskWasDeleted = deletedNodes.some(
            (node) => node.id === selectedTaskId
        );

        if (selectedTaskWasDeleted) {
            handleSelectTask(null);
        }
    }

    async function handleBeforeDelete({nodes: nodesToDelete}: { nodes: WorkflowTaskNode[]; edges: Edge[]; }): Promise<boolean> {
        if (saving || archiving || isArchived) {
            return false;
        }

        const deletesSelectedTask = nodesToDelete.some(
            (node) => node.id === selectedTaskId
        );

        if (deletesSelectedTask && hasUnappliedChanges) {
            window.alert("Apply or discard your task edits before deleting.");

            return false;
        }

        return true;
    }

    async function refreshArchiveTime() {
        if (!(workflowId)) {
            return;
        }

        const response = await apiFetch(`/api/workflows/${workflowId}`);

        if (!(response.ok)) {
            throw new Error("Could not refresh the workflow's archive state.");
        }

        const workflow: WorkflowResponse = await response.json();

        setArchiveTime(workflow.archiveTime);
    }

    async function handleSaveWorkflow() {
        // Return if compiling here because the one place we don't want something to be able to be saved
        // is when it might introduce a race between compiling and saving or cause partial state to compile
        if (saving || archiving || compiling || pendingRecovery || draftError || isArchived || !(currentUserId) || authenticated !== "authenticated") {
            return;
        }

        if (
            !isNewWorkflow && (loadedWorkflowId !== workflowId || workflowVersion === null)
        ) {
            return;
        }

        setSaveMessage(null);
        setSaveError(null);

        if (hasUnappliedChanges) {
            setSaveError("Apply or discard your task edits before saving.");
            return;
        }

        if (!(workflowName.trim()) || workflowName.length > 200) {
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

        const submittedSnapshot = getWorkflowSnapshot(workflowName, nodes, edges);

        let url: string;
        let method: string;
        let request: CreateWorkflowRequest | UpdateWorkflowRequest;

        if (isNewWorkflow) {
            url = "/api/workflows";
            method = "POST";
            request = workflowData;
        } else {
            if (!(workflowId) || workflowVersion === null) {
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

        const pendingWorkflowSave: PendingWorkflowSave = {
            userId: currentUserId,
            workflowId: workflowId,
            workflowVersion: workflowVersion,
            workflowName: workflowName,
            nodes: nodes,
            edges: edges,
            savedSnapshot: savedSnapshot
        };
        const saveDraftKey = getWorkflowDraftKey(currentUserId, workflowId);

        try {
            // A storage failure should not prevent saving the workflow to the server.
            try {
                sessionStorage.setItem(saveDraftKey, JSON.stringify(pendingWorkflowSave));
            } catch {
                setSaveMessage("Browser draft recovery is unavailable. Keep this page open if saving fails.");
            }

            const response = await apiFetch(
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
                const apiError = await getApiErrorResponse(response);

                if (apiError?.code === "WORKFLOW_VERSION_CONFLICT") {
                    setPendingRecovery(pendingWorkflowSave);
                    setDraftConflict(true);
                    throw new Error("This workflow has changed since you loaded it. Download your draft or discard it and load the latest workflow.");
                } else if (apiError?.code === "WORKFLOW_ARCHIVED") {
                    setPendingRecovery(pendingWorkflowSave);

                    try {
                        await refreshArchiveTime();
                    } catch (error) {
                        setDraftError("This workflow is archived, but its current state could not be loaded. Download or discard your draft.");
                        throw error;
                    }

                    throw new Error("This workflow has been archived. Download your draft or discard it.");
                } else if (apiError?.code === "VALIDATION_FAILED") {
                    throw new Error("Some of the workflow information is invalid.");
                } else {
                    throw new Error(apiError?.message ?? `Could not save workflow (${response.status}).`);
                }
            }

            const savedWorkflow: WorkflowResponse = await response.json();

            try {
                sessionStorage.removeItem(saveDraftKey);
            } catch {
                setSaveMessage("Workflow saved, but the browser draft could not be removed.");
            }

            setSavedSnapshot(submittedSnapshot);

            if (isNewWorkflow) {
                const path = `/workflows/${encodeURIComponent(savedWorkflow.id)}`;

                allowedNavigationPath.current = path;
                navigate(path, {replace: true});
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

    async function handleCompileWorkflow() {
        if (
            !(workflowId)
            || loadedWorkflowId !== workflowId
            || saving
            || compiling
            || isArchived
            || workflowVersion === null
        ) {
            return;
        }

        setCompileError(null);
        setLastCompiledWorkflowId(null);

        if (hasUnappliedChanges || hasUnsavedChanges) {
            setCompileError("Apply your task edits and save the workflow before compiling.");

            return;
        }

        setCompiling(true);

        try {
            const response = await apiFetch(
                `/api/workflows/${encodeURIComponent(workflowId)}/compile`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                    },
                    body: JSON.stringify(
                        {
                            expectedVersion: workflowVersion
                        }
                    )
                }
            );

            if (!(response.ok)) {
                const apiError = await getApiErrorResponse(response);

                if (apiError?.code === "WORKFLOW_VERSION_CONFLICT") {
                    throw new Error("This workflow has changed since you loaded it. Reload it before compiling.");
                } else if (apiError?.code === "WORKFLOW_ARCHIVED") {
                    await refreshArchiveTime();
                    throw new Error("This workflow has been archived and cannot be compiled.");
                } else if (apiError?.code === "WORKFLOW_COMPILATION_FAILED") {
                    throw new Error("The workflow could not be compiled. Check the task configuration and dependencies.");
                } else {
                    throw new Error(apiError?.message ?? `Could not compile workflow (${response.status}).`);
                }
            }

            const compiledWorkflow: CompiledWorkflowResponse = await response.json();

            setLastCompiledWorkflowId(compiledWorkflow.compiledWorkflowId);
        } catch (error) {
            setCompileError(error instanceof Error ? error.message : "Could not compile workflow.");
        } finally {
            setCompiling(false);
        }
    }

    async function handleArchiveWorkflow() {
        if (!(workflowId) || loadedWorkflowId !== workflowId || saving || archiving || compiling || isArchived || blocker.state === "blocked") {
            return;
        }

        const confirmationMessage = "Archive this workflow? It will disappear from the workflow list and cannot be edited or started. Existing runs and history will remain available."
            + (needsLeaveWarning ? " Your unsaved changes will be discarded." : "");

        if (!(window.confirm(confirmationMessage))) {
            return;
        }

        setArchiving(true);
        setArchiveError(null);

        try {
            const response = await apiFetch(
                `/api/workflows/${encodeURIComponent(workflowId)}`,
                {method: "DELETE"}
            );

            if (!(response.ok)) {
                const apiError = await getApiErrorResponse(response);
                throw new Error(apiError?.message ?? `Could not archive workflow (${response.status}).`);
            }

            const archived: boolean = await response.json();

            if (!(archived)) {
                throw new Error("The workflow was not archived. It may already have been archived.");
            }

            try {
                if (draftStorageKey !== null) {
                    sessionStorage.removeItem(draftStorageKey);
                }
            } catch {
                // A browser storage failure should not prevent leaving after archiving.
            }

            allowedNavigationPath.current = "/workflows";
            navigate("/workflows", {replace: true});
        } catch (error) {
            setArchiveError(error instanceof Error ? error.message : "Could not archive workflow.");
        } finally {
            setArchiving(false);
        }
    }

    function insertConditionReference(destination: "conditionLeft" | "conditionRight", reference: string) {
        const jsonValue = JSON.stringify(reference);

        if (destination === "conditionLeft") {
            setConditionLeftText(jsonValue);
        } else if (destination === "conditionRight") {
            setConditionRightText(jsonValue);
        }

        setConditionDraftChanged(true);
        setConditionError(null);
        setOutputReferenceDestination(null);
    }

    function insertConfigReference(reference: string) {
        const insertion = configReferenceMode === "jsonValue" ? JSON.stringify(reference) : reference;

        const {start, end} = configSelection.current;

        setConfigText((text) =>
            text.slice(0, start) + insertion + text.slice(end)
        );

        setConfigDraftChanged(true);
        setConfigError(null);
        setOutputReferenceDestination(null);

        requestAnimationFrame(() => {
            const textarea = configTextareaRef.current;
            const cursorPosition = start + insertion.length;

            textarea?.focus();
            textarea?.setSelectionRange(cursorPosition, cursorPosition);
        });
    }

    function openConfigReferencePicker() {
        const textarea = configTextareaRef.current;

        configSelection.current = {
            start: textarea?.selectionStart ?? configText.length,
            end: textarea?.selectionEnd ?? configText.length,
        };

        setOutputReferenceDestination("config");
    }

    // Useful so that I don't have to think about JSX when catching errors
    // I tried to use a similar pattern with other things to display
    // A goal is to separate state from display in the code
    if (authenticated !== "authenticated" || !(currentUserId)) {
        return <p>{authenticated === "loading" ? "Loading user..." : "Sign in to edit workflows."}</p>;
    }

    if (loadError) {
        return <p role="alert">{loadError}</p>;
    }

    if (!(isNewWorkflow) && loadedWorkflowId !== workflowId) {
        return <p>Loading workflow...</p>;
    }

    if (pendingRecovery || draftError) {
        return (
            <div>
                {blocker.state === "blocked" && (
                    <div>
                        <p>You have unfinished changes. Leave without saving them?</p>
                        <button type="button" onClick={() => blocker.reset()}>Stay</button>
                        <button type="button" onClick={() => blocker.proceed()}>Leave without saving</button>
                    </div>
                )}

                <p>
                    {isArchived ? "This workflow has been archived. Its draft cannot be restored. You can download it or discard it to continue."
                        : draftConflict ? "This draft is based on an older workflow version. It cannot overwrite the latest workflow."
                        : pendingRecovery ? "A draft from an unfinished save is available. Restore it or discard it to continue."
                            : "The saved workflow draft could not be read."}
                </p>

                {draftError ? <p role="alert">{draftError}</p> : null}

                {pendingRecovery && !(draftConflict) && !(draftError) && !(isArchived) && (
                    <button className="workflow-action-button" type="button" onClick={handleRestoreDraft}>
                        Restore draft
                    </button>
                )}

                <button className="workflow-action-button" type="button" onClick={handleDownloadDraft}>
                    Download draft
                </button>

                <button className="workflow-action-button" type="button" onClick={handleDiscardDraft}>
                    {isNewWorkflow ? "Discard draft" : "Discard draft and load latest"}
                </button>
            </div>
        );
    }

    return (
        <div className="workflow-page">
            {blocker.state === "blocked" && (
                <div role="alertdialog" aria-labelledby="leave-warning">
                    <p id="leave-warning">
                        {archiving ? "Archiving is in progress. Please stay until it finishes."
                            : saving ? "A save is in progress. Please stay until it finishes." : "You have unfinished changes. Leave and discard them?"}
                    </p>

                    <button type="button" onClick={() => blocker.reset()}>
                        Stay
                    </button>

                    {!(saving || archiving) && (
                        <button type="button" onClick={() => blocker.proceed()}>
                            Leave without saving
                        </button>
                    )}
                </div>
            )}

            <div className="workflow-page-main">
                <div className="workflow-page-header">
                    {isArchived && <p>This workflow has been archived.</p>}
                    <div className="workflow-name-input-container">
                        <input
                            className="workflow-name-input"
                            type="text"
                            disabled={isArchived || archiving}
                            value={workflowName}
                            maxLength={200}
                            onChange={(event) => setWorkflowName(event.target.value)}
                            placeholder="Untitled Workflow"
                        />
                    </div>

                    <div className="workflow-page-actions">
                        <p>Apply configuration and condition edits before saving.</p>

                        <div className="workflow-page-actions-buttons">
                            <button
                                className="workflow-action-button"
                                type="button"
                                onClick={handleArchiveWorkflow}
                                disabled={isNewWorkflow || !editorReady || saving || archiving || compiling || isArchived}
                            >
                                {archiving ? "Archiving..." : "Archive Workflow"}
                            </button>

                            {applicationMode === "server" && (
                                <div className="workflow-permissions-button-area">
                                    <button
                                        className="workflow-action-button manage-permissions-button"
                                        type="button"
                                        onClick={() => setPermissionsModalOpen(true)}
                                        disabled={isNewWorkflow || loadedWorkflowId !== workflowId || saving || archiving}
                                    >
                                        Manage workflow permissions
                                    </button>
                                </div>
                            )}

                            <button
                                className="workflow-action-button"
                                type="button"
                                onClick={handleSaveWorkflow}
                                disabled={saving || archiving || hasUnappliedChanges || isArchived || (!(isNewWorkflow) && workflowVersion === null)}
                            >
                                {saving ? "Saving..." : "Save"}
                            </button>

                            <button
                                className="workflow-action-button"
                                type="button"
                                onClick={handleCompileWorkflow}
                                /* I might change the other buttons to disabled instead of inert
                                 but I want to see which one works better first */
                                disabled={
                                    isNewWorkflow ||
                                    workflowVersion === null ||
                                    !editorReady ||
                                    saving || archiving ||
                                    compiling ||
                                    hasUnappliedChanges ||
                                    hasUnsavedChanges ||
                                    isArchived
                                }
                            >
                                {compiling ? "Compiling..." : "Compile"}
                            </button>
                        </div>

                        <div className="workflow-page-actions-conditional-text">
                            <p>
                                {hasUnappliedChanges ? "Unapplied task edits"
                                    : hasUnsavedChanges ? "Unsaved workflow changes" : "No unsaved changes"}
                            </p>

                            {archiveError ? <p role="alert">{archiveError}</p> : null}
                            {saveError ? <p role="alert">{saveError}</p> : null}
                            {saveMessage ? <p role="status">{saveMessage}</p> : null}

                            {lastCompiledWorkflowId && (
                                <p role="status">
                                    Compilation succeeded.{" "}
                                    <Link
                                        to={`/compiled-workflows/${encodeURIComponent(lastCompiledWorkflowId)}`}
                                    >
                                        Open compiled workflow
                                    </Link>
                                </p>
                            )}

                            {isNewWorkflow ? <p>Create the workflow before compiling it.</p> : null}

                            {(hasUnappliedChanges || hasUnsavedChanges) ? <p>Apply and save your changes before compiling.</p> : null}

                            {compileError ? <p role="alert">{compileError}</p> : null}
                        </div>
                    </div>
                </div>

                <div className="workflow-editor">
                    {taskTypesLoading ? (
                        <p>Loading task types...</p>
                    ) : taskTypesError ? (
                        <div>
                            <p role="alert">{taskTypesError}</p>

                            <button
                                type="button"
                                onClick={() => setTaskTypesRefreshNumber(value => value + 1)}
                            >
                                Retry loading task types
                            </button>
                        </div>
                    ) : (
                        <div inert={saving || archiving || isArchived}>
                            <TaskPalette taskTypes={taskTypes} />
                        </div>
                    )}

                    <div
                        className="workflow-canvas"
                        inert={saving || archiving}
                    >
                        <ReactFlowProvider>
                            {/* handleNodesChange does not handle selection changes, so their effects on nodes must be handled in onSelectTask */}
                            <WorkflowGraph
                                nodes={nodes}
                                edges={displayEdges}
                                onNodesChange={handleNodesChange}
                                onEdgesChange={onEdgesChange}
                                onConnect={handleConnect}
                                onAddTask={handleAddTask}
                                onSelectTask={handleSelectTask}
                                onNodesDelete={handleNodesDelete}
                                onBeforeDelete={handleBeforeDelete}
                                readOnly={isArchived}
                            />
                        </ReactFlowProvider>
                    </div>
                </div>
            </div>

            <aside className={`task-settings ${taskSettingsCollapsed ? "collapsed" : ""}`}>
                <div className="task-settings-header">
                    {!(taskSettingsCollapsed) ? <h2>Task Settings</h2> : null}

                    <button onClick={() => setTaskSettingsCollapsed(!taskSettingsCollapsed)}>
                        {taskSettingsCollapsed ? "<" : ">"}
                    </button>
                </div>

                {!(taskSettingsCollapsed) && (
                    <div className="task-settings-content">
                        {selectedTask ? (
                            <div>
                                <label>
                                    ID:
                                    <input
                                        type="text"
                                        value={taskIdText}
                                        onChange={(event) => {
                                            setTaskIdText(event.target.value);
                                            setTaskIdError(null);
                                        }}
                                        disabled={saving || archiving || isArchived}
                                    />
                                </label>

                                <button
                                    type="button"
                                    onClick={handleApplyTaskId}
                                    disabled={saving || archiving || isArchived || taskIdText === selectedTask.id}
                                >
                                    Change ID
                                </button>

                                {taskIdError ? <p>{taskIdError}</p> : null}

                                <p>Type: {selectedTask.type.name}</p>
                                <p>Version: {selectedTask.type.version}</p>

                                {hasUnappliedChanges && (
                                    <div>
                                        <p>You have unapplied task edits.</p>

                                        <button
                                            type="button"
                                            onClick={() => selectTask(selectedTaskId)}
                                            inert={saving || archiving || isArchived}
                                        >
                                            Discard unapplied edits
                                        </button>
                                    </div>
                                )}

                                <fieldset disabled={saving || archiving || isArchived}>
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

                                    <label inert={saving || archiving || isArchived}>
                                        Configuration JSON

                                        <button
                                            type="button"
                                            disabled={saving || archiving || isArchived}
                                            onClick={openConfigReferencePicker}
                                        >
                                            Insert output reference…
                                        </button>

                                        {(selectedTask && outputReferenceDestination === "config") && (
                                            <div>
                                                <label>
                                                    Insert as
                                                    <select
                                                        value={configReferenceMode}
                                                        onChange={(event) => (
                                                            setConfigReferenceMode(event.target.value === "insideString" ? "insideString" : "jsonValue")
                                                        )}
                                                    >
                                                        <option value="jsonValue">JSON value</option>
                                                        <option value="insideString">Inside a string</option>
                                                    </select>
                                                </label>

                                                <OutputReferencePicker
                                                    key={`${selectedTask.id}:config`}
                                                    currentTaskId={selectedTask.id}
                                                    tasks={nodes.map((node) => node.data.taskDefinition)}
                                                    taskTypeResponses={taskTypeResponses}
                                                    onInsert={insertConfigReference}
                                                    onCancel={() => setOutputReferenceDestination(null)}
                                                />
                                            </div>
                                        )}

                                        <textarea
                                            rows={12}
                                            value={configText}
                                            ref={configTextareaRef}
                                            onChange={(event) => {
                                                setConfigText(event.target.value);
                                                setConfigError(null);
                                                setConfigDraftChanged(true);
                                            }}
                                        />
                                    </label>

                                    <p>Apply your changes before selecting another task.</p>

                                    <button type="button" onClick={handleApplyConfig} inert={saving || archiving || isArchived}>
                                        Apply configuration
                                    </button>

                                    {configError ? <p role="alert">{configError}</p> : null}
                                </fieldset>

                                <fieldset>
                                    <legend>Retry Policy</legend>

                                    <label inert={saving || archiving || isArchived}>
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

                                    <label inert={saving || archiving || isArchived}>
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

                                    <label inert={saving || archiving || isArchived}>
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

                                <fieldset disabled={saving || archiving || isArchived}>
                                    <legend>Condition</legend>

                                    <p>{selectedTask.condition ? "This task has an applied condition." : "This task has no condition."}</p>

                                    <label inert={saving || archiving || isArchived}>
                                        Left value (JSON)
                                        <input
                                            type="text"
                                            value={conditionLeftText}
                                            onChange={(event) => {
                                                setConditionLeftText(event.target.value);
                                                setConditionDraftChanged(true);
                                            }}
                                        />
                                    </label>

                                    <button
                                        type="button"
                                        disabled={saving || archiving || isArchived}
                                        onClick={() => setOutputReferenceDestination("conditionLeft")}
                                    >
                                        Use output reference
                                    </button>

                                    {(selectedTask && outputReferenceDestination === "conditionLeft") && (
                                        <OutputReferencePicker
                                            key={`${selectedTask.id}:conditionLeft`}
                                            currentTaskId={selectedTask.id}
                                            tasks={nodes.map((node) => node.data.taskDefinition)}
                                            taskTypeResponses={taskTypeResponses}
                                            onInsert={(reference) => insertConditionReference("conditionLeft", reference)}
                                            onCancel={() => setOutputReferenceDestination(null)}
                                        />
                                    )}

                                    <label inert={saving || archiving || isArchived}>
                                        Operator
                                        <select
                                            value={conditionOperator}
                                            onChange={(event) => {
                                                setConditionOperator(event.target.value);
                                                setConditionDraftChanged(true);
                                            }}
                                        >
                                            <option value="equals">Equals</option>
                                            <option value="not-equals">Does not equal</option>
                                            <option value="greater-than">Greater than</option>
                                            <option value="greater-than-or-equal">Greater than or equal</option>
                                            <option value="less-than">Less than</option>
                                            <option value="less-than-or-equal">Less than or equal</option>
                                        </select>
                                    </label>

                                    <label inert={saving || archiving || isArchived}>
                                        Right value (JSON)
                                        <input
                                            type="text"
                                            value={conditionRightText}
                                            onChange={(event) => {
                                                setConditionRightText(event.target.value);
                                                setConditionDraftChanged(true);
                                            }}
                                        />
                                    </label>

                                    <button
                                        type="button"
                                        disabled={saving || archiving || isArchived}
                                        onClick={() => setOutputReferenceDestination("conditionRight")}
                                    >
                                        Use output reference
                                    </button>

                                    {(selectedTask && outputReferenceDestination === "conditionRight") && (
                                        <OutputReferencePicker
                                            key={`${selectedTask.id}:conditionRight`}
                                            currentTaskId={selectedTask.id}
                                            tasks={nodes.map((node) => node.data.taskDefinition)}
                                            taskTypeResponses={taskTypeResponses}
                                            onInsert={(reference) => insertConditionReference("conditionRight", reference)}
                                            onCancel={() => setOutputReferenceDestination(null)}
                                        />
                                    )}

                                    <p>Apply changes before selecting another task.</p>

                                    <button
                                        type="button"
                                        onClick={handleApplyCondition}
                                        inert={saving || archiving || isArchived}
                                    >
                                        Apply condition
                                    </button>

                                    <button
                                        type="button"
                                        onClick={handleRemoveCondition}
                                        inert={saving || archiving || isArchived}
                                    >
                                        Remove condition
                                    </button>

                                    {conditionError ? <p role="alert">{conditionError}</p> : null}
                                </fieldset>

                                <label inert={saving || archiving || isArchived}>
                                    <input
                                        type="checkbox"
                                        checked={selectedTask.allowSkipped}
                                        onChange={(event) =>
                                            handleAllowSkippedChange(event.target.checked)
                                        }
                                    />
                                    Allow skipped dependencies
                                </label>

                                <button
                                    type="button"
                                    onClick={handleDeleteSelectedTask}
                                    inert={saving || archiving || isArchived}
                                >
                                    Delete task
                                </button>
                            </div>
                        ) : (
                            <p>Select a task to see its settings.</p>
                        )}
                    </div>
                )}
            </aside>

            {applicationMode === "server"
                && permissionsModalOpen
                && !(isNewWorkflow)
                && loadedWorkflowId === workflowId
                && (
                <PermissionsModal
                    resourceType="workflows"
                    resourceId={workflowId}
                    roles={WORKFLOW_ROLES}
                    onClose={() => setPermissionsModalOpen(false)}
                />
            )}
        </div>
    );
}

export default WorkflowPage;