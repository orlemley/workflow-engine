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
                getId={(workflow) => workflow.id}

                renderButton={(workflow) => (
                    <>
                        <strong>{workflow.name}</strong>
                        <span>Version {workflow.version}</span>
                    </>
                )}

                onSelect={(workflow) => navigate(`/workflows/${workflow.id}`)}
            />
        </div>
    );
}

export default WorkflowsPage;