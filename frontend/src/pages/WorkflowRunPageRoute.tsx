import {useParams} from "react-router-dom";
import WorkflowRunPage from "./WorkflowRunPage";

function WorkflowRunPageRoute() {
    const {workflowRunId} = useParams();

    return <WorkflowRunPage key={workflowRunId} />;
}

export default WorkflowRunPageRoute;