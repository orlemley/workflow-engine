import {useEffect, useState} from "react";
import {Link, useParams} from "react-router-dom";

import WorkflowExecutionGraph from "../components/WorkflowExecutionGraph";
import type {WorkflowRunResponse} from "../types/workflowRunResponse";
import type {WorkflowRunStatus} from "../types/workflowRunStatus";
import type {CompiledWorkflowResponse} from "../types/compiledWorkflowResponse";
import type {CancelWorkflowRunRequest} from "../types/cancelWorkflowRunRequest";
import {apiFetch} from "../lib/api/wrapper.ts";

// Duration between front end refreshes of database workflow run state
// In Milliseconds
const refreshTimeoutMs = 2000;

function isActiveRun(workflowRunStatus: WorkflowRunStatus): boolean {
    return workflowRunStatus === "CREATED" || workflowRunStatus === "RUNNING";
}

function WorkflowRunPage() {
    const {workflowRunId} = useParams();

    const [workflowRun, setWorkflowRun] = useState<WorkflowRunResponse | null>(null);
    const [runError, setRunError] = useState<string | null>(null);

    const [compiledWorkflow, setCompiledWorkflow] = useState<CompiledWorkflowResponse | null>(null);
    const [graphError, setGraphError] = useState<string | null>(null);

    const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);

    const [taskDetailsCollapsed, setTaskDetailsCollapsed] = useState(false);

    const [cancellationReason, setCancellationReason] = useState("");
    const [cancelling, setCancelling] = useState(false);
    const [cancelError, setCancelError] = useState<string | null>(null);
    const [cancelMessage, setCancelMessage] = useState<string | null>(null);

    const [refreshNumber, setRefreshNumber] = useState(0);

    const compiledWorkflowId = workflowRun?.compiledWorkflowId;
    const selectedTask = selectedTaskId ? workflowRun?.tasks[selectedTaskId] : undefined;

    // Refresh workflow run effect
    useEffect(() => {
        if (!(workflowRunId)) {
            return;
        }

        // Avoids typescript ignoring my narrowing because workflowRunId was not defined in this scope
        const validatedWorkflowRunId = workflowRunId;

        const controller = new AbortController();
        let timeoutId: number | undefined;

        async function refreshRun() {
            let refreshAgain = true;

            try {
                const response = await apiFetch(
                    `/api/workflow-runs/${encodeURIComponent(validatedWorkflowRunId)}`,
                    {signal: controller.signal}
                );

                if (!(response.ok)) {
                    throw new Error(`Could not load workflow run (${response.status}).`);
                }

                const data: WorkflowRunResponse = await response.json();

                if (controller.signal.aborted) {
                    return;
                }

                setWorkflowRun(data);
                setRunError(null);

                refreshAgain = isActiveRun(data.workflowRunStatus);
            } catch (error) {
                if (!controller.signal.aborted) {
                    setRunError(
                        error instanceof Error
                            ? error.message
                            : "Could not refresh workflow run."
                    );
                }
            }

            if (!(controller.signal.aborted) && refreshAgain) {
                timeoutId = window.setTimeout(refreshRun, refreshTimeoutMs);
            }
        }

        void refreshRun();

        return () => {
            controller.abort();
            window.clearTimeout(timeoutId);
        };
    }, [workflowRunId, refreshNumber]);

    // Load compiled workflow effect
    useEffect(() => {
        if (!(compiledWorkflowId)) {
            return;
        }

        // Avoids typescript ignoring my narrowing because compiledWorkflowId was not defined in this scope
        const validatedCompiledWorkflowId = compiledWorkflowId;

        const controller = new AbortController();

        async function loadCompiledWorkflow() {
            try {
                const response = await apiFetch(
                    `/api/compiled-workflows/${encodeURIComponent(validatedCompiledWorkflowId)}`,
                    {signal: controller.signal}
                );

                if (!response.ok) {
                    throw new Error(`Could not load compiled workflow for graph structure (${response.status}).`);
                }

                const data: CompiledWorkflowResponse = await response.json();

                if (!(controller.signal.aborted)) {
                    setCompiledWorkflow(data);
                    setGraphError(null);
                }
            } catch (error) {
                if (!controller.signal.aborted) {
                    setGraphError(error instanceof Error ? error.message : "Could not load compiled workflow for graph structure.");
                }
            }
        }

        void loadCompiledWorkflow();

        return () => controller.abort();
    }, [compiledWorkflowId]);

    async function handleCancelRun() {
        if (
            !(workflowRun)
            || workflowRun.workflowRunId !== workflowRunId
            || !(isActiveRun(workflowRun.workflowRunStatus))
            || cancelling
        ) {
            return;
        }

        const request: CancelWorkflowRunRequest = {
            reason: cancellationReason.trim() || null,
        };

        setCancelling(true);
        setCancelError(null);
        setCancelMessage(null);

        try {
            const response = await apiFetch(
                `/api/workflow-runs/${encodeURIComponent(workflowRunId)}/cancel`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(request)
                }
            );

            if (!(response.ok)) {
                throw new Error(`Could not cancel workflow run (${response.status}).`);
            }

            setCancelMessage("Cancellation request accepted.");
        } catch (error) {
            setCancelError(error instanceof Error ? error.message : "Could not cancel workflow run.");
        } finally {
            setCancelling(false);

            // Setting this prompts the useEffect() that polls database state
            // I think that this fits the model because when you click run for the first time, the useEffect() also runs as the page component loads,
            // So I think that another request that comes directly from the user should also immediately run the useEffect() too instead of waiting until the next refresh time
            setRefreshNumber((current) => current + 1);
        }
    }

    if (!(workflowRunId)) {
        return <p>No workflow run ID was provided.</p>;
    }

    if (!(workflowRun) || workflowRun.workflowRunId !== workflowRunId) {
        return (
            <div>
                <h1>Workflow Run</h1>
                <p>Loading workflow run...</p>
                {runError ? <p role="alert">{runError}</p> : null}
            </div>
        );
    }

    return (
        <div className="workflow-run-page">
            <div className="workflow-run-page-main">
                <div className="workflow-run-page-header">
                    <div className="workflow-run-info">
                        <div className="workflow-run-title">
                            <div className="workflow-run-title-row">
                                <h1>Workflow Run</h1>

                                <span className={`workflow-run-status ${workflowRun.workflowRunStatus.toLowerCase()}`}>
                                    {workflowRun.workflowRunStatus}
                                </span>
                            </div>

                            <p className="workflow-run-id">{workflowRun.workflowRunId}</p>
                        </div>

                        <div className="workflow-run-metadata">
                            <div>
                                <span className="workflow-run-metadata-label">Created</span>
                                <span>{new Date(workflowRun.creationTime).toLocaleString()}</span>
                            </div>

                            <div>
                                <span className="workflow-run-metadata-label">Started</span>
                                <span>{workflowRun.startTime ? new Date(workflowRun.startTime).toLocaleString() : "Not started"}</span>
                            </div>

                            <div>
                                <span className="workflow-run-metadata-label">Completed</span>
                                <span>{workflowRun.completionTime ? new Date(workflowRun.completionTime).toLocaleString() : "Not completed"}</span>
                            </div>
                        </div>

                        <div>
                            <span>
                                Source workflow:{" "}
                                <Link to={`/workflows/${encodeURIComponent(workflowRun.workflowId)}`}>
                                    {workflowRun.workflowName}
                                </Link>
                            </span>
                        </div>

                        <Link to={`/compiled-workflows/${encodeURIComponent(workflowRun.compiledWorkflowId)}`}>
                            Open compiled workflow
                        </Link>

                        {runError ? <p role="alert">{runError} Displaying the last received state.</p> : null}
                    </div>

                    <div className="workflow-run-page-actions">
                        {isActiveRun(workflowRun.workflowRunStatus) && (
                            <fieldset disabled={cancelling}>
                                <legend>Cancel run</legend>

                                <label>
                                    Reason (optional)
                                    <input
                                        type="text"
                                        value={cancellationReason}
                                        onChange={(event) => setCancellationReason(event.target.value)
                                    }
                                    />
                                </label>

                                <button
                                    className="workflow-run-action-button"
                                    type="button"
                                    onClick={handleCancelRun}
                                >
                                    {/* Wrote "Cancel run" instead of "Cancel" because I really don't want it to look like it cancels the menu or anything like that */}
                                    {cancelling ? "Cancelling..." : "Cancel run"}
                                </button>
                            </fieldset>
                        )}

                        {cancelError ? <p role="alert">{cancelError}</p> : null}
                        {cancelMessage ? <p role="status">{cancelMessage}</p> : null}

                        {workflowRun.cancellationReason ? <p>Cancellation reason: {workflowRun.cancellationReason}</p> : null}
                    </div>
                </div>

                <div className="workflow-run-graph">
                    {graphError ? (
                        <p role="alert">{graphError}</p>
                    ) : (compiledWorkflow && compiledWorkflow.compiledWorkflowId === workflowRun.compiledWorkflowId) ? (
                        <WorkflowExecutionGraph
                            key={compiledWorkflow.compiledWorkflowId}
                            compiledTaskSummaries={compiledWorkflow.tasks}
                            dependencies={compiledWorkflow.dependencies}
                            taskRuns={workflowRun.tasks}
                            selectedTaskId={selectedTaskId}
                            onSelectTask={setSelectedTaskId}
                        />
                    ) : (
                        <p>Loading graph structure...</p>
                    )}
                </div>
            </div>

            <aside className={`task-run-details ${taskDetailsCollapsed ? "collapsed" : ""}`}>
                <div className="task-run-details-header">
                    {!(taskDetailsCollapsed) ? <h2>Task Details</h2> : null}

                    <button onClick={() => setTaskDetailsCollapsed(!taskDetailsCollapsed)}>
                        {taskDetailsCollapsed ? "<" : ">"}
                    </button>
                </div>
                {!(taskDetailsCollapsed) && (
                    <div className="task-run-details-content">
                        {selectedTask ? (
                            <div>
                                <p>ID: {selectedTask.taskId}</p>
                                <p>Status: {selectedTask.taskRunStatus}</p>
                                <p>Started: {selectedTask.startTime ?? "Not started"}</p>
                                <p>Completed: {selectedTask.completionTime ?? "Not completed"}</p>

                                <h3>Output</h3>
                                <pre style={{overflowX: "auto"}}>
                                    {JSON.stringify(selectedTask.output, null, 2)}
                                </pre>

                                {selectedTask.taskFailure && (
                                    <>
                                        <h3>Failure</h3>
                                        <p>{selectedTask.taskFailure.message}</p>
                                        <pre style={{overflowX: "auto"}}>
                                            {JSON.stringify(selectedTask.taskFailure, null, 2)}
                                        </pre>
                                    </>
                                )}
                            </div>
                        ) : (
                            <p>Select a task to inspect its execution.</p>
                        )}
                    </div>
                )}
            </aside>
        </div>
    );
}

export default WorkflowRunPage;