import {useNavigate} from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type {CompiledWorkflowSummaryResponse} from "../types/compiledWorkflowSummaryResponse";

function CompiledWorkflowsPage() {
    const navigate = useNavigate();

    return (
        <div>
            <h1>Compiled Workflows</h1>

            <ResourceList<CompiledWorkflowSummaryResponse>
                url="/api/compiled-workflows"
                getId={(compiledWorkflowSummary) => compiledWorkflowSummary.compiledWorkflowId}

                renderButton={(compiledWorkflowSummary) => (
                    <>
                        <strong>{compiledWorkflowSummary.compiledWorkflowId}</strong>
                        <span>Workflow: {compiledWorkflowSummary.workflowName ?? compiledWorkflowSummary.workflowId}</span>
                    </>
                )}

                onSelect={(compiledWorkflowSummary) => navigate(`/compiled-workflows/${compiledWorkflowSummary.compiledWorkflowId}`)}
            />
        </div>
    );
}

export default CompiledWorkflowsPage;