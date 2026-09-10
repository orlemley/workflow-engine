import { useNavigate, Route, Routes } from "react-router-dom";
import "./App.css";
import WorkflowRunsPage from "./pages/WorkflowRunsPage.tsx";
import CompiledWorkflowsPage from "./pages/CompiledWorkflowsPage.tsx";
import WorkflowsPage from "./pages/WorkflowsPage.tsx";
import WorkflowPage from "./pages/WorkflowPage.tsx";
import CompiledWorkflowPage from "./pages/CompiledWorkflowPage.tsx";
import WorkflowRunPage from "./pages/WorkflowRunPage.tsx";
import WorkflowPageRoute from "./pages/WorkflowPageRoute.tsx";

function HomePage() {
    return (
        <>
            <h1>Workflow Engine</h1>
            <p>Select something from the menu.</p>
        </>
    );
}

function Sidebar() {
    const navigate = useNavigate();

    return (
        <aside className="sidebar">
            <h2>Workflow Engine</h2>

            <button onClick={() => navigate(-1)}>
                ← Back
            </button>

            <button onClick={() => navigate("/")}>
                Home
            </button>

            <button onClick={() => navigate("/workflows")}>
                Workflows
            </button>

            <button onClick={() => navigate("/compiled-workflows")}>
                Compiled Workflows
            </button>

            <button onClick={() => navigate("/workflow-runs")}>
                Workflow Runs
            </button>
        </aside>
    );
}

function App() {
    return (
        <div className="app">
            <Sidebar></Sidebar>

            <main className="content">
                <Routes>
                    <Route path="/" element={<HomePage />} />

                    <Route
                        path="/workflows"
                        element={<WorkflowsPage />}
                    />

                    <Route
                        path="/workflows/new"
                        element={<WorkflowPage key="new" />}
                    />

                    <Route
                        path="/workflows/:workflowId"
                        element={<WorkflowPageRoute />}
                    />

                    <Route
                        path="/compiled-workflows"
                        element={<WorkflowPageRoute />}
                    />

                    <Route
                        path="/compiled-workflows/:compiledWorkflowId"
                        element={<CompiledWorkflowPage />}
                    />

                    <Route
                        path="/workflow-runs"
                        element={<WorkflowRunsPage />}
                    />

                    <Route
                        path="/workflow-runs/:workflowRunId"
                        element={<WorkflowRunPage />}
                    />
                </Routes>
            </main>
        </div>
    );
}

export default App;