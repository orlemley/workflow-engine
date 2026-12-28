import WorkflowPage from "./WorkflowPage.tsx";
import {useParams} from "react-router-dom";
import {useAuth} from "../contexts/auth/AuthProvider.tsx";

// Changing the workflow or authenticated user re mounts the page and resets all the editor state
function WorkflowPageRoute() {
    const {workflowId} = useParams();
    const {currentUser, authenticated} = useAuth();

    return <WorkflowPage key={JSON.stringify([currentUser?.userId, authenticated, workflowId ?? "new"])} />;
}

export default WorkflowPageRoute