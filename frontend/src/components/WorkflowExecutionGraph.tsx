import {useEffect, useState} from "react";
import {
    Background,
    Controls,
    MarkerType,
    ReactFlow,
    type Edge,
    type XYPosition,
} from "@xyflow/react";
import ELK from "elkjs/lib/elk.bundled.js";
import type { ElkNode } from "elkjs/lib/elk-api";
import "@xyflow/react/dist/style.css";
import type {CompiledTaskSummaryDto} from "../types/compiledTaskSummaryDto";
import type {DependencyDto} from "../types/dependencyDto";
import type {TaskRunResponse} from "../types/taskRunResponse";
import type {WorkflowExecutionTaskNode} from "../types/workflowExecutionTaskNode";
import WorkflowExecutionTaskNodeView from "./WorkflowExecutionTaskNodeView";

type WorkflowExecutionGraphProps = {
    compiledTaskSummaries: CompiledTaskSummaryDto[];
    dependencies: DependencyDto[];
    taskRuns?: Record<string, TaskRunResponse>;
    selectedTaskId: string | null;
    onSelectTask: (taskId: string | null) => void;
};

type LayoutResult = {
    compiledTaskSummaries: CompiledTaskSummaryDto[];
    dependencies: DependencyDto[];
    positions: Map<string, XYPosition>;
    error: string | null;
};

const nodeWidth = 220;
const nodeHeight = 100;

const nodeTypes = {
    workflowExecutionTask: WorkflowExecutionTaskNodeView,
};

function WorkflowExecutionGraph({compiledTaskSummaries, dependencies, taskRuns, selectedTaskId, onSelectTask,}: WorkflowExecutionGraphProps) {
    const [layout, setLayout] = useState<LayoutResult | null>(null);

    useEffect(() => {
        let cancelled = false;
        const elk = new ELK();

        async function calculateLayout() {
            try {
                const graph: ElkNode = {
                    id: "root",
                    layoutOptions: {
                        "elk.algorithm": "layered",
                        "elk.direction": "RIGHT",
                        "elk.spacing.nodeNode": "40",
                        "elk.layered.spacing.nodeNodeBetweenLayers": "80",
                    },
                    children: compiledTaskSummaries.map(
                        (compiledTaskSummary) => (
                            {
                                id: compiledTaskSummary.taskId,
                                width: nodeWidth,
                                height: nodeHeight,
                            }
                        )
                    ),
                    edges: dependencies.map(
                        (dependency, index) => (
                            {
                                id: `dependency-${index}`,
                                sources: [dependency.from],
                                targets: [dependency.to],
                            }
                        )
                    ),
                };

                const result = await elk.layout(graph);
                const positions = new Map<string, XYPosition>();

                for (const child of result.children ?? []) {
                    positions.set(
                        child.id,
                        {
                            x: child.x ?? 0,
                            y: child.y ?? 0,
                        }
                    );
                }

                if (!(cancelled)) {
                    setLayout(
                        {
                            compiledTaskSummaries: compiledTaskSummaries,
                            dependencies: dependencies,
                            positions: positions,
                            error: null,
                        }
                    );
                }
            } catch (error) {
                if (!(cancelled)) {
                    setLayout(
                        {
                            compiledTaskSummaries: compiledTaskSummaries,
                            dependencies: dependencies,
                            positions: new Map<string, XYPosition>(),
                            error: error instanceof Error ? error.message : "Could not arrange the graph.",
                        }
                    );
                }
            }
        }

        void calculateLayout();

        return () => {
            cancelled = true;
            elk.terminateWorker();
        };
    }, [compiledTaskSummaries, dependencies]);

    if (compiledTaskSummaries.length === 0) {
        return <p>This compiled workflow has no tasks.</p>;
    }

    if (
        !(layout)
        || layout.compiledTaskSummaries !== compiledTaskSummaries
        || layout.dependencies !== dependencies
    ) {
        return <p>Arranging graph...</p>;
    }

    if (layout.error) {
        return <p role="alert">{layout.error}</p>;
    }

    // ELK only supplies layout positions, not anything else about how the graph is constructed
    // React flow still contructs the graph

    // Creates react flow nodes using the layout data from ELK
    const nodes: WorkflowExecutionTaskNode[] = compiledTaskSummaries.map(
        (compiledTaskSummary) => (
            {
                id: compiledTaskSummary.taskId,
                type: "workflowExecutionTask",
                position: layout.positions.get(compiledTaskSummary.taskId) ?? { x: 0, y: 0 },
                selected: selectedTaskId === compiledTaskSummary.taskId,
                style: {
                    width: nodeWidth,
                    height: nodeHeight
                },
                data: {
                    compiledTaskSummary: compiledTaskSummary,
                    taskRun: taskRuns?.[compiledTaskSummary.taskId]
                }
            }
        )
    );

    // Creates react flow edges using the layout data from ELK
    const edges: Edge[] = dependencies.map(
        (dependency, index) => (
            {
                id: `dependency-${index}`,
                source: dependency.from,
                target: dependency.to,
                type: "smoothstep",
                selectable: false,
                markerEnd: {
                    type: MarkerType.ArrowClosed
                }
            }
        )
    );

    return (
        <div className="react-flow">
            <ReactFlow<WorkflowExecutionTaskNode>
                nodes={nodes}
                edges={edges}
                nodeTypes={nodeTypes}
                nodesDraggable={false}
                nodesConnectable={false}
                edgesReconnectable={false}
                deleteKeyCode={null}
                selectionOnDrag={false}
                onNodeClick={(_event, node) => onSelectTask(node.id)}
                onPaneClick={() => onSelectTask(null)}
                fitView
            >
                <Background />
                <Controls showInteractive={false} />
            </ReactFlow>
        </div>
    );
}

export default WorkflowExecutionGraph;