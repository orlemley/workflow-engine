import { useNavigate } from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type { WorkflowRunSummary } from "../types/workflowRunSummary";

function WorkflowRunsPage() {
    const navigate = useNavigate();

    return (
        <div>
            <h1>Workflow Runs</h1>

            <ResourceList<WorkflowRunSummary>
                url="/api/workflow-runs"
                getId={(run) => run.workflowRunId}

                renderButton={(run) => (
                    <>
                        <strong>{run.workflowRunId}</strong>
                        <span>{run.workflowRunStatus}</span>
                    </>
                )}

                onSelect={(run) => navigate(`/workflow-runs/${run.workflowRunId}`)}
            />
        </div>
    );
}

export default WorkflowRunsPage;