import {useNavigate, Route, Routes, NavLink} from "react-router-dom";
import "./css/App.css";
import WorkflowRunsPage from "./pages/WorkflowRunsPage.tsx";
import CompiledWorkflowsPage from "./pages/CompiledWorkflowsPage.tsx";
import WorkflowsPage from "./pages/WorkflowsPage.tsx";
import CompiledWorkflowPage from "./pages/CompiledWorkflowPage.tsx";
import WorkflowPageRoute from "./pages/WorkflowPageRoute.tsx";
import WorkflowRunPageRoute from "./pages/WorkflowRunPageRoute.tsx";
import HomePage from "./pages/HomePage.tsx";
import {AuthProvider, useAuth} from "./contexts/auth/AuthProvider.tsx";

function Sidebar() {
    const navigate = useNavigate();

    const {authenticated, retryAuthentication} = useAuth();

    return (
        <aside className="sidebar">
            <div className="sidebar-header">
                <h2 className="sidebar-title">Workflow Engine</h2>
            </div>

            <div className="sidebar-navigation">
                <button
                    className="sidebar-back-button"
                    onClick={() => navigate(-1)}
                >
                    ← Back
                </button>

                <div className="sidebar-page-links-area">
                    <NavLink
                        to="/"
                        className={({isActive}) => isActive ? "sidebar-page-link active" : "sidebar-page-link"}
                    >
                        Home
                    </NavLink>

                    <NavLink
                        to="/workflows"
                        className={({isActive}) => isActive ? "sidebar-page-link active" : "sidebar-page-link"}
                    >
                        Workflows
                    </NavLink>

                    <NavLink
                        to="/compiled-workflows"
                        className={({isActive}) => isActive ? "sidebar-page-link active" : "sidebar-page-link"}
                    >
                        Compiled Workflows
                    </NavLink>

                    <NavLink
                        to="/workflow-runs"
                        className={({isActive}) => isActive ? "sidebar-page-link active" : "sidebar-page-link"}
                    >
                        Workflow Runs
                    </NavLink>
                </div>

                <div className="sidebar-login-area">
                    {authenticated === "unauthenticated" ? (
                        <a
                            href="/oauth2/authorization/sso"
                            className="login-link"
                        >
                            Login
                        </a>
                    ) : authenticated === "error" ? (
                        <>
                            <p role="alert">Error authenticating user</p>

                            <button
                                className="login-retry-button"
                                onClick={retryAuthentication}
                            >
                                Retry
                            </button>
                        </>
                    ) : null}
                </div>
            </div>
        </aside>
    );
}

function App() {
    return (
        <AuthProvider>
            <div className="app">
                <Sidebar></Sidebar>

                <main className="content">
                    <Routes>
                        <Route
                            path="/"
                            element={<HomePage />}
                        />

                        <Route
                            path="/workflows"
                            element={<WorkflowsPage />}
                        />

                        <Route
                            path="/workflows/new"
                            element={<WorkflowPageRoute />}
                        />

                        <Route
                            path="/workflows/:workflowId"
                            element={<WorkflowPageRoute />}
                        />

                        <Route
                            path="/compiled-workflows"
                            element={<CompiledWorkflowsPage />}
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
                            element={<WorkflowRunPageRoute />}
                        />
                    </Routes>
                </main>
            </div>
        </AuthProvider>
    );
}

export default App;