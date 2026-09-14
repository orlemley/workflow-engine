import {useNavigate} from "react-router-dom";
import ResourceList from "../components/ResourceList";
import type {WorkflowSummaryResponse} from "../types/workflowSummaryResponse.ts";

function WorkflowsPage() {
    const navigate = useNavigate();

    return (
        <div className="workflows-page">
            <div className="resource-page-header">
                <div>
                    <h1>Workflows</h1>
                    <p>Create and manage saved workflow definitions.</p>
                </div>

                <div className="workflows-page-actions">
                    <button
                        className="workflows-action-button"
                        type="button"
                        onClick={() => navigate("/workflows/new")}
                    >
                        + New Workflow
                    </button>
                </div>
            </div>

            <ResourceList<WorkflowSummaryResponse>
                url="/api/workflows"
                getId={(workflowSummary) => workflowSummary.id}

                renderButton={(workflowSummary) => (
                    <>
                        <div className="resource-button-main">
                            <span className="resource-title">{workflowSummary.name}</span>
                            <span className="resource-subtitle">Version {workflowSummary.version}</span>
                        </div>

                        <div className="resource-button-metadata">
                            <span>Updated</span>
                            <span>{workflowSummary.updateTime ? new Date(workflowSummary.updateTime).toLocaleString() : "—"}</span>
                        </div>
                    </>
                )}

                onSelect={(workflowSummary) => navigate(`/workflows/${workflowSummary.id}`)}
                getSortTime={(workflowSummary) => (workflowSummary.updateTime ?? workflowSummary.creationTime)}
            />
        </div>
    );
}

export default WorkflowsPage;