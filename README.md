# Workflow Engine

A workflow engine and visual editor for building, validating, and executing dependency-based workflows.

The project includes a Java workflow engine, a React-based workflow editor and execution viewer, and an Electron desktop build that packages the application for local use.

Workflows are built as directed graphs of tasks. Tasks can consume outputs from earlier tasks, run conditionally, retry after failures, and are scheduled for execution as their dependencies become satisfied. The project includes a visual workflow editor, execution monitoring, persistent run state, and a Java workflow engine separated from the web application.

![Alt text](images/full-screen-workflow-page.png)

## Features

- **Persistent workflow scheduling and dispatch** — the scheduler advances workflows from persisted state, promotes retries, evaluates completed dependencies, claims ready task attempts, and dispatches work subject to worker capacity.
- **Workflow compilation and validation** — workflow definitions are validated before execution, including task types, inputs, dependencies, output references, conditions, retry policies, and cyclic dependencies.
- **Task output references and inferred dependencies** — task inputs and conditions can reference outputs from other tasks; those references are compiled and automatically incorporated into the workflow's dependency graph.
- **Retries and failure classification** — failed executions are tracked as individual attempts, with configurable retry strategies and task-specific classification of retryable and non-retryable failures.
- **Lease-based execution and recovery** — workers use leases and heartbeats while executing tasks. Expired attempts and interrupted successor processing can be recovered, and unfinished workflows are resumed when the application starts.
- **Conditional execution** — tasks can run or be skipped based on runtime values, including outputs produced by earlier tasks in the workflow.
- **Visual workflow editor and run viewer** — create dependency graphs interactively, configure task inputs and conditions, inspect inferred dependencies, compile workflows, and visualize the state of tasks during execution.
- **REST API for workflow management and execution** — the Spring backend exposes endpoints used by the frontend to create and compile workflow definitions, start and inspect workflow runs, and control execution.
- **Extensible task types** — task types define their own schemas, compilation behavior, input/output mapping, execution logic, and failure classification through a registry-based system.
- **Authentication and permissions** — server users sign in through an OIDC provider. Roles control access to workflow definitions, execution, runs, and permission management.
- **Concurrent editing and draft recovery** — version checks prevent conflicting saves from overwriting another user's changes, and drafts from unfinished saves can be restored or downloaded.

## Workflow Editor

The web UI provides a graph-based editor for creating workflow definitions.

Tasks can be dragged from the task palette onto the graph. Connecting two tasks creates a dependency between them. Each task can then be configured individually.

The editor supports:

- task creation, deletion, renaming, and positioning
- dependency creation through graph edges
- task-specific configuration
- retry policies
- task conditions
- references to outputs from other tasks
- saving workflow definitions
- compiling a saved workflow

Output references also create dependencies where necessary. This allows data flow between tasks to be represented as part of the workflow graph rather than handled manually during execution.

Workflow saves check the version loaded by the editor. If another user has saved a newer version, the conflicting save is rejected. Draft recovery is kept separately for each user and workflow in the browser session. A draft can be restored when its version matches, or downloaded as JSON before discarding it and loading the latest workflow. The downloaded draft is a recovery copy, not an import file for the engine's JSON loader.

![Alt text](images/task-settings-config.png) ![Alt text](images/task-settings-retry-policy.png) ![Alt text](images/task-settings-condition.png)

## Compilation

Workflow definitions are compiled before they can be executed.

Compilation validates the workflow and produces a `CompiledWorkflow` containing the information needed by the execution engine, including:

- compiled task inputs
- validated task types and versions
- dependencies
- predecessor and successor relationships
- root tasks
- topological ordering
- retry policies
- compiled task conditions
- task output references

The compiler rejects invalid definitions such as:

- missing or duplicate task IDs
- unknown task types or versions
- references to nonexistent tasks
- self-dependencies
- invalid retry policies
- invalid task inputs
- invalid output references
- cyclic dependency graphs

Separating compilation from execution means structural and configuration errors can be caught before a workflow run starts.

## Execution Engine

A workflow run is advanced from persistent state rather than executed as a single in-memory sequence.

The scheduler repeatedly examines the current state of the workflow and determines which transitions are valid. It initializes root tasks, evaluates completed dependencies, promotes eligible retries, skips tasks whose conditions fail, claims ready task attempts, and determines when the workflow has reached a terminal state.

Execution is split between scheduling and dispatch:

- the **scheduler** decides what work is eligible to run
- the **task dispatcher** controls available worker capacity and submits claimed attempts for execution
- **task workers** execute individual attempts and report their results back into persistent state
- completion, failure, retry timing, and recovered work can trigger another workflow advancement

This allows the workflow to progress incrementally as its persisted state changes instead of depending on one long-running execution loop.

### Scheduling and dispatch

When a task becomes ready, the scheduler first reserves worker capacity through the task dispatcher.

If capacity is available, the scheduler claims a new attempt for the task and assigns it to a worker. The dispatcher then submits that attempt for execution.

If all workers are busy, the workflow is left waiting instead of claiming work that cannot immediately execute. When capacity becomes available again, the dispatcher requests another advancement of the waiting workflow.

After an attempt finishes, its worker capacity is released and the workflow is advanced again so the scheduler can process the result and determine what should happen next.

Workflow advancement requests are coalesced per workflow run so multiple events do not cause competing scheduler loops to advance the same workflow simultaneously.

### Dependency processing and conditions

When a task reaches a terminal state, the scheduler evaluates the tasks that depend on it.

For each successor, the scheduler examines the states of its predecessors and determines whether the task should:

- become ready for execution
- remain blocked while other predecessors finish
- be skipped
- fail because a required predecessor failed

Task conditions are evaluated at this stage and can use compiled runtime values, including outputs produced by earlier tasks.

Tasks can also be configured to allow skipped predecessors when that behavior is valid for the workflow.

### Task runs and attempts

The engine tracks the logical state of a task separately from the individual attempts used to execute it.

A task run represents one task within a workflow run. Each execution or retry is stored as a separate task attempt.

This allows the engine to preserve attempt history while still treating multiple retries as one logical task in the workflow.

### Retries

Each task can define a retry policy containing:

- retry strategy
- maximum number of attempts
- initial retry delay

Task implementations classify failures so the engine can distinguish retryable failures from permanent failures.

When an attempt fails with a retryable error and attempts remain, the task enters a retry-waiting state rather than immediately creating another attempt. The scheduler promotes the task once its retry time becomes eligible, at which point a new attempt can be claimed and dispatched.

If the retry limit is exhausted or the failure is classified as non-retryable, the task transitions to a permanent failure state.

### Leases and heartbeats

Claimed task attempts use leases so the engine can distinguish active execution from abandoned work.

While a worker is executing an attempt, it periodically sends heartbeats that extend the attempt's lease.

If heartbeats stop and the lease expires, the scheduler can detect that the attempt is no longer being actively processed. The engine can then recover the task instead of leaving the workflow permanently blocked by an abandoned attempt.

Lease recovery is bounded so repeatedly abandoned work eventually transitions to a permanent failure instead of being recovered indefinitely.

### Successor-processing recovery

The engine also protects scheduler-side dependency processing with leases.

When the scheduler begins processing the successors of a completed task, that processing is claimed temporarily. If the scheduler is interrupted before successor processing finishes, the claim can expire and a later workflow advancement can recover and continue the work.

This prevents a completed task from leaving its downstream tasks permanently unprocessed because the application stopped during dependency propagation.

### Workflow recovery

Workflow state is persisted throughout execution.

When the application starts, unfinished workflow runs can be discovered and advanced again from their stored state. The scheduler can recover expired task attempts, resume incomplete successor processing, promote retries whose delays have elapsed, and continue scheduling work that is ready to run.

Because execution decisions are derived from persisted state, a workflow does not depend on the lifetime of the process that originally started it.



## Built-in Task Types

The default task registry currently includes:

| Task type | Purpose |
| --- | --- |
| `http.request` | Send an HTTP request |
| `file.read` | Read data from a file |
| `file.write` | Write data to a file |
| `json.create` | Build JSON data |
| `json.extract` | Extract data from JSON |
| `print.message` | Print a message |

The file tasks are currently only available on desktop mode.

Each task type is registered with its own input and output schemas, input compiler, runtime executor, mappers, and failure classification behavior.

The task registry is designed so additional task types can be added without changing the core workflow scheduler.

## Workflow Runs

Compiled workflows can be started as workflow runs through the application.

The run view displays the compiled dependency graph alongside the current state of each task. Individual task details can be inspected to see execution state and failure information.

Runs can also be cancelled through the API/UI.

![Alt Image](images/ran-workflow-run.png) ![Alt Image](images/failed-task-run-details.png)
## Architecture

The project separates workflow definition, compilation, scheduling, execution, persistence, and presentation.

```text
                         ┌──────────────────────┐
                         │   React Web Client   │
                         │ Editor / Run Viewer  │
                         └──────────┬───────────┘
                                    │
                                 REST API
                                    │
                         ┌──────────▼───────────┐
                         │ Spring Web Application│
                         └──────────┬───────────┘
                                    │
                    ┌───────────────┴───────────────┐
                    │                               │
                    ▼                               ▼
           Workflow Compiler                 Workflow Runs
                    │                               │
                    ▼                               ▼
           Compiled Workflow          Workflow Advance Dispatcher
                                                    │
                                                    ▼
                                             Task Scheduler
                                        ┌───────────┼───────────┐
                                        │           │           │
                                        │           │           │
                                        ▼           ▼           ▼
                                  Persisted    Retry / Lease   Ready Work
                                    State        Timing
                                        │                       │
                                        │                       ▼
                                        │                Task Dispatcher
                                        │                       │
                                        │                Worker Capacity
                                        │                       │
                                        │                       ▼
                                        │                  Task Workers
                                        │                       │
                                        │              result / heartbeat
                                        │                       │
                                        └───────────────┬───────┘
                                                        │
                                                        ▼
                                                   PostgreSQL

                         task completion / capacity / timers
                                      │
                                      └──────► request workflow advance
```

The execution engine is event-driven around workflow advancement. Task completion, available worker capacity, retry timing, lease expiration, and recovery can all cause a workflow to be advanced again.

The scheduler derives the next valid transitions from persistent state, while the dispatcher limits concurrent execution and assigns claimed task attempts to workers.

The core engine is implemented separately from the web layer. Execution state is accessed through an `ExecutionStateManager` abstraction, with both database-backed and in-memory implementations in the codebase.

## Authentication and Permissions

Server users sign in through an OIDC provider, which can connect the application to an organization's existing SSO system. A user account and default space are created on first login. New workflows use the user's default space unless another space is selected through the API.

Workflow permissions can be granted directly or inherited from a space. Space owners and administrators have access to workflows in that space. Users with permission to manage a workflow's permissions can assign roles through the editor:

- **Viewer** — read the workflow definition.
- **Operator** — read the workflow, view runs, execute it, and cancel runs.
- **Editor** — read, edit, and compile the workflow.
- **Admin** — manage the workflow, its runs, and user roles.

## Frontend

The frontend is built with React and TypeScript.

[React Flow / XYFlow](https://reactflow.dev/) is used for the interactive workflow graph. Workflow execution graphs are automatically arranged using ELK before being rendered.

The frontend includes pages for:

- workflow definitions
- workflow editing
- compiled workflows
- workflow runs
- individual run inspection

## Backend

The backend is written in Java and exposes the workflow system through a Spring web application.

The backend is divided into several major areas:

```text
workflow.engine.compilation   Workflow validation and compilation
workflow.engine.execution     Scheduling, workers, attempts, retries, and recovery
workflow.engine.state         Execution-state abstraction
workflow.engine.state.database
                              PostgreSQL-backed execution state
workflow.engine.state.memory  In-memory execution state
workflow.engine.task          Task type registration and interfaces
workflow.engine.task.tasks    Built-in task implementations
workflow.engine.workflow      Workflow definition model
workflow.web                  REST API, services, persistence, and DTOs
```

Database schema changes are managed through versioned migrations.

## Tech Stack

**Backend**

- Java
- Spring
- PostgreSQL
- Jackson
- Flyway database migrations

**Frontend**

- React
- TypeScript
- React Flow / XYFlow
- ELK graph layout

**Desktop Packaging**

- Electron

## Application Modes

The Electron desktop application runs locally with a single user and bundled Java and PostgreSQL components. It provides local file access and does not require an OIDC provider.

Server mode provides a multi-user web application with OIDC authentication and a configured PostgreSQL database. Workflow access is controlled through permissions, and local file tasks are disabled in this mode.

## Running the Application

### Desktop Release

The easiest way to run the application is through the packaged Electron release.

The desktop build includes the Java runtime and PostgreSQL components required by the application, so they do not need to be installed separately.

**[Download the latest release](https://github.com/orlemley/workflow-engine/releases/latest)**

### Running from Source

To run the frontend and backend separately for development, install:

- Java
- Maven
- Node.js
- npm
- PostgreSQL

The database connection can be configured using:

```text
WORKFLOW_DB_URL
WORKFLOW_DB_USER
WORKFLOW_DB_PASSWORD
```

By default, the backend expects PostgreSQL at:

```text
jdbc:postgresql://localhost:5433/workflow_engine
```

### Start the backend

From the repository root, using the local configuration file above:

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=server,dev"
```

The backend runs at:

```text
http://localhost:8080
```

### Start the frontend

From the frontend project directory:

```bash
npm install
npm run dev
```

Then open:

```text
http://localhost:5173
```

### Server

Server mode runs as a Docker container and requires a PostgreSQL database and an OIDC provider. The deployment files are in [server/workflow-engine-server](server/workflow-engine-server). Copy `application.properties.example` to `application.properties` beside `compose.yaml` and replace the database and OIDC placeholders with your settings. Docker mounts this file into the container when the application starts.

Create the database before starting the application. Configure an HTTPS reverse proxy or load balancer for the application's hostname and register `https://YOUR_HOSTNAME/login/oauth2/code/sso` as a callback URL with the OIDC provider. Keep the configuration file private because it contains credentials.

From the directory containing `compose.yaml`, start the application with:

```bash
docker compose up -d
```

## Example Workflow

An example workflow could:

1. send an HTTP request,
2. pass the response to a JSON extraction task,
3. reference the extracted value from another task,
4. conditionally run a later task based on that value, and
5. retry an operation if it encounters a retryable failure.

This demonstrates both dependency ordering and data passing between otherwise independent task implementations.

## Project Status

This project is currently in development and I plan to add more features.

Current areas for further development include:

- More task types
- Support for workers on servers other than the one scheduling them
- Multiserver engine stability
- Major UI improvements
- Improvements in multi-user related things like potential edit locks on resources
- HTTP task security improvements/HTTP task policies
- Fine-tuning of run cancellation, scheduling, and task inputs