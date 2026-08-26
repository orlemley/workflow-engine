package workflow.engine.compilation;

import workflow.engine.policy.RetryPolicy;
import workflow.engine.support.TestHelpers;
import workflow.engine.task.*;
import workflow.engine.workflow.TaskDefinition;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TaskConditionCompilerTest {
    @Test
    void rejectsOrderingComparisonBetweenStringAndInteger() {
        TaskType taskType = new TaskType("basic", 1);

        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder().register(TestHelpers.createBasicTestRegistration(taskType));
        TaskRegistry taskRegistry = taskRegistryBuilder.buildTaskRegistry();

        TaskDefinition task1 = TestHelpers.createBasicTaskWithInputField("task-1", "example input");

        TaskCondition taskCondition = new TaskCondition("{{task-1.exampleOutput}}", ConditionOperator.GREATER_THAN, 10);

        TaskDefinition task2 = new TaskDefinition("task-2", taskType, Map.of("exampleInput", "input"), RetryPolicy.none(), taskCondition, false);

        Map<String, TaskDefinition> taskDefinitions = new LinkedHashMap<>();

        taskDefinitions.put("task-1", task1);
        taskDefinitions.put("task-2", task2);

        TaskCompilationContext context = new TaskCompilationContext("task-2", taskDefinitions, taskRegistry);

        TaskConditionCompiler taskConditionCompiler = new TaskConditionCompiler(new ValueCompiler());

        assertThrows(WorkflowCompilationException.class, () -> taskConditionCompiler.compile(taskCondition, context));
    }
}