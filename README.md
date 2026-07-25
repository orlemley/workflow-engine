# Workflow Engine

A small Java workflowDefinition engine that loads workflowDefinition definitions from JSON, validates task dependencies, compiles an execution plan, and runs tasks in dependency order.

The project supports:

- Task definitions loaded from JSON
- Validation of workflow inputs, outputs, and dependencies
- Separate JSON, Definition, Compilation, and Execution stages
- Topological sorting
- Built-in task types
- Graph-aware workflow execution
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
                workflowDefinition/
                    TaskDefinition.java
                    Dependency.java
                    WorkflowDefinition.java
                task/
                    tasks/
                        DefaultTaskRegistryCreator.java
                        Built in task-specific classes
                    TaskRegistry.java
                    TaskRegistryBuilder.java
                    TaskType.java
                    TaskTypeRegistration.java
                policy/
                    RetryPolicy.java
                    RetryStrategy.java
                io/
                    WorkflowJsonLoader.java
                    TaskTypeJson.java
                    RetryPolicyJson.java
                    TaskJson.java
                    DependencyJson.java
                    WorkflowJson.java
                state/
                    TaskState.java
                    WorkflowState.java
                resolution/
                    TaskInputResolver.java
                validation/
                    WorkflowValidator.java
                graph/
                    TopologicalSorter.java
                compilation/
                    WorkflowCompiler.java
                    CompiledWorkflow.java
                    WorkflowCompilationException.java
                    TaskInputCompiler.java
                    TaskCompilationContext.java
                    CompiledTask.java
                    CompiledTaskInput.java
                    ValueCompiler.java
                    ReferenceCollector.java
                    OutputReference.java
                    value/
                        ValueSchema
                        AnySchema
                        BooleanSchema
                        IntegerSchema
                        NumberSchema
                        StringSchema
                        ListSchema
                        ObjectSchema
                        CompiledValue
                        LiteralValue
                        ListValue
                        ObjectValue
                        OutputReferenceValue
                        TemplateValue
                        TemplatePart
                        StringTemplatePart
                        OutputReferenceTemplatePart
                execution/
                    WorkflowExecutor.java
                    WorkflowExecutionResult.java
                    WorkflowStatus.java
                    WorkflowExecutionException.java
                    TaskExecutor.java
                    TaskExecutionContext.java
                    TaskExecutionResult.java
                    TaskAttemptExecutor.java
                    TaskAttemptResult.java
                    TaskInputMapper.java
                    TaskOutputMapper.java
                    TaskStatus.java
                    ValueValidator.java
                    WorkflowStatus.java
    test/
        engine/
            compilation/
            execution/
            graph/
            resolution/
            state/
            task/
            workflow/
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
git clone <https://github.com/orlemley/workflowDefinition-engine>
cd workflowDefinition-engine
```

### 2. Build the project

This project uses Maven. From the project root, run:

```bash
mvn clean package
```

### 3. Run a workflowDefinition

To validate and run a workflowDefinition:

```bash
java -jar target/workflowDefinition-engine.jar --run <your-workflowDefinition-path>.json
```

To validate a workflowDefinition without running it:
```bash
java -jar target/workflowDefinition-engine.jar --validate <your-workflowDefinition-path>.json
```

---

## Example Workflow JSON

```text
{
  "id": "write-file-example",
  "tasks": [
    {
      "id": "task-1",
      "type": {
        "name": "print.message",
        "version": 1
      },
      "config": {
        "message": "Starting workflowDefinition"
      }
    },
    {
      "id": "task-2",
      "type": {
        "name": "file.write",
        "version": 1
      },
      "retryPolicy": {
        "strategy": "fixed-delay",
        "maxAttempts": 3,
        "initialDelayMs": 0
      },
      "config": {
        "path": "folder/file.txt",
        "text": "Write file example text",
        "mode": "write"
      }
    },
    {
      "id": "task-3",
      "type": {
        "name": ""print.message",
        "version": 1
      },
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

To put a previous task's output into a config field, use {{<task-id>.<output-name>}} inside a string.

Example:

```text
config: {
    "path": "{{task-2.path}}",
    "text": "Task 1's output was {{task-1.text}}"
}
```

---

## Running Tests

```bash
mvn test
```

## Current Status

This is an early-stage workflowDefinition engine project. It currently focuses on the core execution model and JSON-based workflowDefinition loading.

Planned improvements may include:

 - More built-in task types
 - Better CLI
 - Better visualization/logging of outputs
 - Conditional tasks
 - Parallel execution
 - Workflow persistence and resumability
 - Drag-and-drop workflowDefinition editor
 - Ability to create and use task plugins
 - Web layer