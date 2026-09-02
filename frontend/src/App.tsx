import { useNavigate, Route, Routes } from "react-router-dom";
import "./App.css";

function HomePage() {
    return (
        <>
            <h1>Workflow Engine</h1>
            <p>Select something from the menu.</p>
        </>
    );
}

function WorkflowsPage() {
    return (
        <>
            <h1>Workflows</h1>

            <ul>
                <li>Example Workflow 1</li>
                <li>Example Workflow 2</li>
                <li>Example Workflow 3</li>
            </ul>
        </>
    );
}

function CompiledPage() {
    return <h1>Compiled Workflows</h1>;
}

function RunsPage() {
    return <h1>Workflow Runs</h1>;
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

            <button onClick={() => navigate("/compiled")}>
                Compiled
            </button>

            <button onClick={() => navigate("/runs")}>
                Runs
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
                    <Route path="/workflows" element={<WorkflowsPage />} />
                    <Route path="/compiled" element={<CompiledPage />} />
                    <Route path="/runs" element={<RunsPage />} />
                </Routes>
            </main>
        </div>
    );
}

export default App;