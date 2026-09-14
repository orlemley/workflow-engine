import {useNavigate} from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type {WorkflowRunSummaryResponse} from "../types/workflowRunSummaryResponse";

function WorkflowRunsPage() {
    const navigate = useNavigate();

    return (
        <div className="workflow-runs-page">
            <div className="resource-page-header">
                <div>
                    <h1>Workflow Runs</h1>
                    <p>Recent workflow executions</p>
                </div>
            </div>

            <ResourceList<WorkflowRunSummaryResponse>
                url="/api/workflow-runs"
                getId={(workflowRunSummary) => workflowRunSummary.workflowRunId}

                renderButton={(workflowRunSummary) => (
                    <>
                        <div className="resource-button-main">
                            <span className="resource-title">{workflowRunSummary.workflowName}</span>
                            <span className="resource-subtitle">Run {workflowRunSummary.workflowRunId}</span>
                        </div>

                        <div className="resource-button-metadata">
                            <span className={`run-status ${workflowRunSummary.workflowRunStatus.toLowerCase()}`}>
                              {workflowRunSummary.workflowRunStatus}
                            </span>

                            <span>
                                {(workflowRunSummary.completionTime ?? workflowRunSummary.startTime ?? workflowRunSummary.creationTime)
                                    ? new Date(workflowRunSummary.completionTime ?? workflowRunSummary.startTime ?? workflowRunSummary.creationTime).toLocaleString()
                                    : "—"}
                            </span>
                        </div>
                    </>
                )}

                onSelect={(workflowRunSummary) => navigate(`/workflow-runs/${workflowRunSummary.workflowRunId}`)}
                getSortTime={(workflowRunSummary) => (workflowRunSummary.completionTime ?? workflowRunSummary.startTime ?? workflowRunSummary.creationTime)}
            />
        </div>
    );
}

export default WorkflowRunsPage;