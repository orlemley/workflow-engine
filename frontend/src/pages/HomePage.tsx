import { useNavigate } from "react-router-dom";

function HomePage() {
    const navigate = useNavigate();

    return (
        <main className="home-page">
            <section className="home-page-header">
                <h1>Workflow Engine</h1>

                <p>
                    Manage workflow definitions, compiled workflows, and workflow runs.
                </p>

                <button
                    className="home-create-workflow-button"
                    onClick={() => navigate("/workflows/new")}
                >
                    + Create Workflow
                </button>
            </section>

            <section className="home-page-navigation">
                <button
                    className="home-card"
                    onClick={() => navigate("/workflows")}
                >
                    <h2>Workflows</h2>

                    <p>Create, edit, and manage workflow definitions.</p>

                    <span className="home-card-link">View workflows →</span>
                </button>

                <button
                    className="home-card"
                    onClick={() => navigate("/compiled-workflows")}
                >
                    <h2>Compiled Workflows</h2>

                    <p>View workflows that have been compiled and are ready for execution.</p>

                    <span className="home-card-link">View compiled workflows →</span>
                </button>

                <button
                    className="home-card"
                    onClick={() => navigate("/workflow-runs")}
                >
                    <h2>Workflow Runs</h2>

                    <p>Monitor workflow executions and review previous runs.</p>

                    <span className="home-card-link">View workflow runs →</span>
                </button>
            </section>
        </main>
    );
}

export default HomePage;