# Workflow Engine

A Java workflow orchestration engine that loads workflow definitions from JSON, compiles their dependency graph, and executes tasks asynchronously.

The engine supports task dependencies, parallel execution, retries, task attempts, leases, and recovery of expired attempts.

The project demonstrates:

- Workflow definitions loaded from JSON
- Workflow compilation and dependency validation
- Dependency-aware task scheduling
- Parallel execution of independent tasks
- PostgreSQL database persistence
- Task outputs referenced by downstream tasks
- Retry policies and delayed retries
- Conditional tasks
- Task attempts and attempt history
- Attempt leases and recovery of expired attempts
- Heartbeat service that renews attempt leases
- Workflow and task execution state
- Spring boot REST API
- A TypeScript/React frontend
- A drag and drop workflow editor

---

## Project Structure

```text
src/
    main/
        java/
            engine/
                WorkflowEngine.java
                WorkflowEngineBuilder.java
                WorkflowEngineCloseables.java
                cli/
                    Main.java
                workflow/
                    TaskDefinition.java
                    Dependency.java
                    WorkflowDefinition.java
                task/
                    tasks/
                        DefaultTaskRegistryCreator.java
                        Built in task-specific classes
                    ConditionOperator.java
                    TaskCondition.java
                    TaskRegistry.java
                    TaskRegistryBuilder.java
                    TaskType.java
                    TaskTypeRegistration.java
                policy/
                    RetryPolicy.java
                    RetryStrategy.java
                    RetryDelayCalculator.java
                    TaskLeasePolicy.java
                    FixedDurationTaskLeasePolicy.java
                io/
                    WorkflowJsonLoader.java
                    TaskTypeJson.java
                    RetryPolicyJson.java
                    TaskJson.java
                    DependencyJson.java
                    WorkflowJson.java
                    TaskConditionJson.java
                state/
                    ExecutionStateManager.java
                    CompiledWorkflowSnapshot.java
                    WorkflowRunSnapshot.java
                    TaskRunSnapshot.java
                    TaskAttemptSnapsht.java
                    TaskAttemptSnapshotResult.java
                    WorkflowRunStatus.java
                    TaskRunStatus.java
                    TaskAttemptStatus.java
                    ExpiredAttemptResult.java
                    TaskClaimRequest.java
                    WorkflowHashKey.java
                    database/
                        DatabaseExecutionStateManager.java
                        CompiledValueJsonConverter.java
                        ExecutionStateStorageException.java
                        IllegalStorageResultException.java
                        json/
                            JSON persistence models
                    memory/
                        InMemoryExecutionStateManager.java
                        StoredCompiledWorkflow.java
                        MutableWorkflowRun.java
                        MutableTaskRun.java
                        MutableTaskAttempt.java
                        TaskRunKey.java
                        RetryWaitEntry.java
                        AttemptLeaseExpirationEntry.java
                        SuccessorProcessingLeaseExpirationEntry.java
                resolution/
                    TaskInputResolver.java
                    TaskOutputProvider.java
                hash/
                    CompiledWorkflowHasher
                    HashWriter
                    HashFormat
                values/
                    ImmutableValues.java
                graph/
                    TopologicalSorter.java
                compilation/
                    WorkflowCompiler.java
                    CompiledWorkflow.java
                    WorkflowCompilationException.java
                    TaskInputCompiler.java
                    DefaultTaskInputCompiler.java
                    TaskCompilationContext.java
                    CompiledTask.java
                    CompiledTaskInput.java
                    ValueCompiler.java
                    ReferenceCollector.java
                    OutputReference.java
                    CompiledTaskCondition.java
                    CompiledConditionValue.java
                    TaskConditionCompiler.java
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
                    TaskScheduler.java
                    TaskDispatcher.java
                    TaskWorker.java
                    AttemptHeartbeatService.java
                    WorkflowWakeUpService.java
                    WorkflowAdvanceDispatcher.java
                    AttemptLeaseController.java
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
                    TaskFailureClassifier.java
                    DefaultTaskFailureClassifier.java
                    TaskFailure.java
                    TaskFailurePhase.java
                    TaskFailureType.java
                    AttemptLeaseFinalResult.java
                    DependencyEvalutation.java
                    DependencyDecision.java
                    Retryability.java
                    TaskAttemptExecutionResult.java
                    SuccessTaskAttemptExecutionResult.java
                    FailureTaskAttemptExecutionResult.java
                    TransitionsAttemptResult.java
                    WorkflowCompletionResult.java
                    ConditionEvaluator.java
                    TaskSkipType.java
                    
            resources/
                db/
                    migration/
                        V1__create_execution_state.sql
                        V2__create_execution_state_indexes.sql
    test/
        engine/
            compilation/
            execution/
            graph/
            policy/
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

 - Jackson
 - JUnit
 - Mockito

---

## Workflow Model

## Execution Model

A workflow is compiled into a dependency graph and then scheduled for execution.

Each task has a task run, which may contain one or more task attempts.

A task attempt can:

- succeed
- fail
- be retried
- expire its lease and be recovered

Independent tasks can execute concurrently.

Retryable failures place a task into a retry wait state until its next eligible attempt.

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
  "id": "write-file-example",
  "tasks": [
    {
      "id": "task-1",
      "type": {
        "name": "print.message",
        "version": 1
      },
      "config": {
        "message": "Starting workflow"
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
        "name": "print.message",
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

`http.request`

Makes an http request and outputs the response.

Required config:

```text
{
    "method": "get",
    "url": "https://example.com",
    "headers": optional map,
    "body": optional string,
    "timeoutMs": 10000
}
```

`json.extract`

Gets the value associated with a path from a JSON string.

Required config:

```text
{
    "json": "\"values\": {\"text\": \"example text\"}",
    "path": "values.text"
}
```

`json.extract`

Turns a value into a JSON string.

Required config:

```text
{
    "value": {
        text: "example text",
        example_data: {
            numbers: [1, 2, 3],
            message: "task-1 returned {{task-1.body}}"
        }
    }
}
```

---

## Retry Policies

## Retry Policies

Tasks can optionally define a retry policy.

Supported strategies:

- `none`
- `fixed-delay`
- `exponential-backoff`

Retryable failures create a new task attempt after the configured delay, up to the maximum number of attempts.

Example:

Example:

```text
"retryPolicy": {
  "strategy": "fixed-delay",
  "maxAttempts": 3,
  "initialDelayMs": 1000
}
```

---

## Attempt Recovery

Task attempts are assigned a lease while running.

A heartbeat service is supposed to keep these leases alive as long as a worker is running, but if an attempt's lease expires before it completes, the engine can recover the attempt and create a new attempt according to the task's retry policy.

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

## Task Conditions

Tasks can include conditions.

Conditions can include both literal values and output references

Here is an example of a condition:

```text
condition: {
    "left": "{{task-1.text}}",
    "operator": "equals",
    "right": "success"
}
```

Here is a list of the operators included in this workflow engine:

`equals`/`=`  
`not-equals`/`!=`  
`greater-than`/`>`  
`greater-than-equal`/`>=`  
`less-than`/`<`  
`less-than-equal`/`<=`  

Tasks can also include a field called allowSkipped.

This field decides whether a task should still be run if it has predecessors who were skipped due to not meeting their conditions.

Even if this field is marked `true`, failed predecessors will still prevent the task from running, and the task will also not run if it has no succeeded predecessors.

This field is marked `false` by default unless entered in JSON.

---

## Running Tests

```bash
mvn test
```

## Current Status

This is an early-stage workflow engine project focused on demonstrating the core concepts of a workflow orchestration engine.

Version 0.9 includes:

- TypeScript/React frontend
- Drag-and-drop workflow editor
- Workflow resumability
- Dependency-aware scheduling
- Parallel task execution
- Database persistence of workflow state
- Task retries
- Conditional tasks
- Task attempt history
- Attempt leases and recovery
- Workflow/task execution state
- JSON workflow loading
- CLI execution

Planned improvements may include:

 - More built-in task types
 - Packaged Desktop App
 - Ability to create and use task plugins