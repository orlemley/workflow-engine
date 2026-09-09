import {useNavigate} from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type {WorkflowSummaryResponse} from "../types/workflowSummaryResponse.ts";

function WorkflowsPage() {
    const navigate = useNavigate();

    return (
        <div>
            <h1>Workflows</h1>

            <button
                type="button"
                onClick={() => navigate("/workflows/new")}
            >
                New workflow
            </button>

            <ResourceList<WorkflowSummaryResponse>
                url="/api/workflows"
                getId={(workflowSummary) => workflowSummary.id}

                renderButton={(workflowSummary) => (
                    <>
                        <strong>{workflowSummary.name}</strong>
                        <span>Version {workflowSummary.version}</span>
                    </>
                )}

                onSelect={(workflowSummary) => navigate(`/workflows/${workflowSummary.id}`)}
            />
        </div>
    );
}

export default WorkflowsPage;