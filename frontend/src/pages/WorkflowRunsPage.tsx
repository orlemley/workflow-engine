import {useNavigate} from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type {WorkflowRunSummaryResponse} from "../types/workflowRunSummaryResponse";

function WorkflowRunsPage() {
    const navigate = useNavigate();

    return (
        <div>
            <h1>Workflow Runs</h1>

            <ResourceList<WorkflowRunSummaryResponse>
                url="/api/workflow-runs"
                getId={(workflowRunSummary) => workflowRunSummary.workflowRunId}

                renderButton={(workflowRunSummary) => (
                    <>
                        <strong>{workflowRunSummary.workflowRunId}</strong>
                        <span>{workflowRunSummary.workflowRunStatus}</span>
                    </>
                )}

                onSelect={(workflowRunSummary) => navigate(`/workflow-runs/${workflowRunSummary.workflowRunId}`)}
            />
        </div>
    );
}

export default WorkflowRunsPage;