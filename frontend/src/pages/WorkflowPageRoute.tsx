import WorkflowPage from "./WorkflowPage.tsx";
import {useParams} from "react-router-dom";

// This gets the workflow id from the url and uses it to make the key
// The only purpose of this is so that changing the workflow id always re mounts the page and resets all the state
function WorkflowPageRoute() {
    const {workflowId} = useParams();

    return <WorkflowPage key={workflowId ?? "new"} />;
}

export default WorkflowPageRoute