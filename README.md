# Workflow Engine

A small Java workflow engine that loads workflow definitions from JSON, validates task dependencies, compiles an execution plan, and runs tasks in dependency order.

The project supports:

- Task definitions loaded from JSON
- Dependency validation
- Topological sorting
- Built-in task types
- Retry policies
- Tasks utilizing previous tasks' outputs
- Workflow execution results
- A simple command-line interface

---

## Project Structure

```text
src/
    main/
        java/
            engine/
                cli/
                    Main.java
                workflow/
                    TaskDefinition.java
                    Dependency.java
                    Workflow.java
                task/
                    tasks/
                        DefaultTasks.java
                        Built-in Tasks and Factories
                    TaskContext.java
                    TaskFactory.java
                    TaskRegistry.java
                    TaskResult.java
                    WorkflowTask.java
                policy/
                    RetryPolicy.java
                    RetryStrategy.java
                io/
                    WorkflowJsonLoader.java
                    RetryPolicy.java
                    TaskJson.java
                    DependencyJson.java
                    WorkflowJson.java
                validation/
                    WorkflowValidator.java
                graph/
                    TopologicalSorter.java
                compilation/
                    WorkflowCompiler.java
                    ExecutionPlan.java
                execution/
                    WorkflowExecutor.java
                    WorkflowExecutorResult.java
                    WorkflowStatus.java
                    TaskExecutor.java
                    TaskExecutionResult.java
                    TaskStatus.java
```

---

## Requirements

 - Java 17 or later
 - Maven

## Dependencies

 - jackson
 - JUnit

---

## Getting Started

### 1. Clone the repository

```bash
git clone <https://github.com/orlemley/workflow-engine>
cd workflow-engine
```

### 2. Build the project

This project uses Maven. From the project root, run:

```bash
mvn clean package
```

### 3. Run a workflow

To validate and run a workflow:

```bash
java -jar target/workflow-engine.jar --run <your-workflow-path>.json
```

To validate a workflow without running it:
```bash
java -jar target/workflow-engine.jar --validate <your-workflow-path>.json
```

---

## Example Workflow JSON

```text
{
  "id": "retry-example",
  "tasks": [
    {
      "id": "task-1",
      "type": "print.message",
      "config": {
        "message": "Starting workflow"
      }
    },
    {
      "id": "task-2",
      "type": "fail-then-succeed",
      "retryPolicy": {
        "strategy": "fixed-delay",
        "maxAttempts": 3,
        "initialDelayMs": 0
      },
      "config": {
        "failuresBeforeSuccess": 2,
        "successMessage": "Success",
        "failureMessage": "Failure"
      }
    },
    {
      "id": "task-3",
      "type": "print.message",
      "config": {
        "message": "Workflow finished"
      }
    }
  ],
  "dependencies": [
    {
      "from": "task-1",
      "to": "task-2"
    },
    {
      "from": "task-2",
      "to": "task-3"
    }
  ]
}
```

---

## Built-in Task Types

`print.message`

Prints a message.

Required config:

```text
{
    "message": "Example message"
}
```

`fail`

Always fails and puts a failure message into its TaskResult.

Required config:

```text
{
    "failureMessage": "Example message"
}
```

`succeed`

Always succeeds and prints a message.

Required config:

```text
{
    "successMessage": "Example message"
}
```

`fail-then-succeed`

Fails for a configured number of attempts and then succeeds.

Required config:

```text
{
    "failuresBeforeSuccess": 3,
    "successMessage": "Example message",
    "failureMessage": "Example message"
}
```

`file.write`

Writes text to a file at a configured path. Can use "write" or "append" mode.

Required config:

```text
{
    "path": "folder/path",
    "text": "text to write",
    "mode": "append"
}
```

`file.read`

Reads text from a file at a configured path.

Required config:

```text
{
    "path": "folder/path"
}
```

---

## Retry Policies

Tasks can include an optional retryPolicy.

If no retry policy is provided, the task defaults to no retries.

Supported strategies:
 - none
 - fixed-delay
 - exponential-backoff

Example:

```text
"retryPolicy": {
  "strategy": "fixed-delay",
  "maxAttempts": 3,
  "initialDelayMs": 1000
}
```

---

## Using Outputs at Runtime

Task config fields can include the outputs of previous tasks in the same workflow.

To put a previous task's output into a config field, use {{<task-id>.output}} inside a string.

Example:

```text
config: {
    "path": "{{task-2.output}}",
    "text": "Task 1's output was {{task-1.output}}"
}
```

---

## Running Tests

```bash
mvn test
```

## Current Status

This is an early-stage workflow engine project. It currently focuses on the core execution model and JSON-based workflow loading.

Planned improvements may include:

 - More built-in task types
 - Better CLI
 - Better visualization/logging of outputs
 - Conditional tasks
 - Parallel execution
 - Workflow persistence and resumability
 - Drag-and-drop workflow editor
 - Ability to create and use task plugins
 - Web layer