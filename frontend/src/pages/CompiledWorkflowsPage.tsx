import { useNavigate } from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type { CompiledWorkflowSummary } from "../types/compiledWorkflowSummary";

function CompiledWorkflowsPage() {
    const navigate = useNavigate();

    return (
        <div>
            <h1>Compiled Workflows</h1>

            <ResourceList<CompiledWorkflowSummary>
                url="/api/compiled-workflows"
                getId={(workflow) => workflow.compiledWorkflowId}

                renderButton={(workflow) => (
                    <>
                        <strong>{workflow.compiledWorkflowId}</strong>
                        <span>Workflow: {workflow.workflowId}</span>
                    </>
                )}

                onSelect={(workflow) => navigate(`/compiled-workflows/${workflow.compiledWorkflowId}`)}
            />
        </div>
    );
}

export default CompiledWorkflowsPage;