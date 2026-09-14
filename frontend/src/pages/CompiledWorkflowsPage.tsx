import {useNavigate} from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type {CompiledWorkflowSummaryResponse} from "../types/compiledWorkflowSummaryResponse";

function CompiledWorkflowsPage() {
    const navigate = useNavigate();

    return (
        <div className="compiled-workflows-page">
            <div className="resource-page-header">
                <div>
                    <h1>Compiled Workflows</h1>
                    <p>Previously compiled workflow snapshots</p>
                </div>
            </div>

            <ResourceList<CompiledWorkflowSummaryResponse>
                url="/api/compiled-workflows"
                getId={(compiledWorkflowSummary) => compiledWorkflowSummary.compiledWorkflowId}

                renderButton={(compiledWorkflowSummary) => (
                    <>
                        <div className="resource-button-main">
                            <span className="resource-title">{compiledWorkflowSummary.workflowName ?? compiledWorkflowSummary.workflowId}</span>
                            <span className="resource-subtitle">{compiledWorkflowSummary.compiledWorkflowId}</span>
                        </div>

                        <div className="resource-button-metadata">
                            <span>Created</span>
                            <span>{compiledWorkflowSummary.creationTime ? new Date(compiledWorkflowSummary.creationTime).toLocaleString() : "—"}</span>
                        </div>
                    </>
                )}

                onSelect={(compiledWorkflowSummary) => navigate(`/compiled-workflows/${compiledWorkflowSummary.compiledWorkflowId}`)}
                getSortTime={(compiledWorkflowSummary) => compiledWorkflowSummary.creationTime}
            />
        </div>
    );
}

export default CompiledWorkflowsPage;