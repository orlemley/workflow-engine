import {useEffect, useState} from "react";
import {Link, useNavigate, useParams} from "react-router-dom";
import type {CompiledWorkflowResponse} from "../types/compiledWorkflowResponse";
import WorkflowExecutionGraph from "../components/WorkflowExecutionGraph";
import type {StartWorkflowRunRequest} from "../types/startWorkflowRunRequest";
import type {WorkflowRunResponse} from "../types/workflowRunResponse";
import {apiFetch} from "../lib/api/wrapper.ts";
import type {WorkflowResponse} from "../types/workflowResponse.ts";
import {getApiErrorResponse} from "../utils/errorHandling.ts";
import type {ApiErrorResponse} from "../types/apiErrorResponse.ts";

// Structured slightly different from WorkflowPage
// In workflow page, a missing workflow id doesn't cause everything to immediately not render
// because the editor and task palette can exist independently of a workflow id.
// Here everything is simpler because the compiled workflow is immutable and the page is meaningless without an id
// So this page mirrors the load part of the workflow page fairly heavily
function CompiledWorkflowPage() {
    const navigate = useNavigate();
    const {compiledWorkflowId} = useParams();

    const [archiveTime, setArchiveTime] = useState<string | null>(null);
    const isArchived = archiveTime !== null;

    const [compiledWorkflow, setCompiledWorkflow] = useState<CompiledWorkflowResponse | null>(null);

    const [loadError, setLoadError] = useState<string | null>(null);

    const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);

    const [startingRun, setStartingRun] = useState(false);
    const [runError, setRunError] = useState<string | null>(null);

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

                if (!(response.ok)) {
                    throw new Error(`Could not load compiled workflow (${response.status}).`);
                }

                const data: CompiledWorkflowResponse = await response.json();

                const workflowResponse = await apiFetch(
                    `/api/workflows/${data.workflowId}`,
                    {signal: controller.signal}
                );

                if (!(workflowResponse.ok)) {
                    throw new Error("Could not load source workflow.");
                }

                const workflow: WorkflowResponse = await workflowResponse.json();

                if (!(controller.signal.aborted)) {
                    setArchiveTime(workflow.archiveTime);
                    setCompiledWorkflow(data);
                    setLoadError(null);
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setLoadError(error instanceof Error ? error.message : "Could not load compiled workflow.");
                }
            }
        }

        void loadCompiledWorkflow();

        return () => controller.abort();
    }, [compiledWorkflowId]);

    async function refreshArchiveTime() {
        if (!(compiledWorkflow?.workflowId)) {
            return;
        }

        const response = await apiFetch(
            `/api/workflows/${compiledWorkflow.workflowId}`
        );

        if (!(response.ok)) {
            throw new Error("Could not refresh the workflow's archive state.");
        }

        const workflow: WorkflowResponse = await response.json();
        setArchiveTime(workflow.archiveTime);
    }

    async function handleRunWorkflow() {
        if (
            !(compiledWorkflow)
            || compiledWorkflow.compiledWorkflowId !== compiledWorkflowId
            || startingRun
            || isArchived
        ) {
            return;
        }

        const request: StartWorkflowRunRequest = {
            compiledWorkflowId: compiledWorkflow.compiledWorkflowId,
        };

        setStartingRun(true);
        setRunError(null);

        try {
            const response = await apiFetch(
                "/api/workflow-runs",
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(request)
                }
            );

            if (!(response.ok)) {
                const apiErrorResponse: ApiErrorResponse | null = await getApiErrorResponse(response);

                if (apiErrorResponse?.code === "WORKFLOW_ARCHIVED") {
                    await refreshArchiveTime();

                    throw new Error("Could not start workflow run because the source workflow is archived.");
                }

                throw new Error(`Could not start workflow run (${response.status}).`);
            }

            const workflowRun: WorkflowRunResponse = await response.json();

            navigate(`/workflow-runs/${encodeURIComponent(workflowRun.workflowRunId)}`);
        } catch (error) {
            setRunError(error instanceof Error ? error.message : "Could not start workflow run.");
        } finally {
            setStartingRun(false);
        }
    }

    if (!(compiledWorkflowId)) {
        return <p>No compiled workflow ID was provided.</p>;
    }

    // Useful so that I don't have to think about JSX when catching errors
    // I tried to use a similar pattern with other things to display
    // A goal is to separate state from display in the code
    if (loadError) {
        return <p role="alert">{loadError}</p>;
    }

    if (!(compiledWorkflow) || compiledWorkflow.compiledWorkflowId !== compiledWorkflowId) {
        return <p>Loading compiled workflow...</p>;
    }

    return (
        <div className="compiled-workflow-page">
            <div className="compiled-workflow-page-header">
                <div className="compiled-workflow-info">
                    <h1>
                        Source workflow:{" "}
                        <Link to={`/workflows/${encodeURIComponent(compiledWorkflow.workflowId)}`}>
                            {compiledWorkflow.workflowName ?? compiledWorkflow.workflowId}
                        </Link>
                        {isArchived && <span>{" (Archived)"}</span>}
                    </h1>

                    <p className="compiled-workflow-subtitle">Compiled Workflow</p>
                    <p className="compiled-workflow-id">ID: {compiledWorkflow.compiledWorkflowId}</p>

                    <p>Tasks: {compiledWorkflow.tasks.length}</p>
                </div>

                <div className="compiled-workflow-page-actions">
                    <button
                        className="compiled-workflow-action-button"
                        type="button"
                        onClick={handleRunWorkflow}
                        disabled={startingRun || isArchived}
                    >
                        {startingRun ? "Starting..." : "Run"}
                    </button>

                    {runError ? <p role="alert">{runError}</p>: null}
                </div>
            </div>

            <div className="compiled-workflow-graph">
                <WorkflowExecutionGraph
                    key={compiledWorkflow.compiledWorkflowId}
                    compiledTaskSummaries={compiledWorkflow.tasks}
                    dependencies={compiledWorkflow.dependencies}
                    selectedTaskId={selectedTaskId}
                    onSelectTask={setSelectedTaskId}
                />
            </div>
        </div>


    );
}

export default CompiledWorkflowPage;