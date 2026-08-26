package workflow.engine.compilation;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import workflow.engine.graph.TopologicalSorter;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.support.TestHelpers;
import workflow.engine.task.*;
import workflow.engine.workflow.Dependency;
import workflow.engine.workflow.TaskDefinition;
import workflow.engine.workflow.WorkflowDefinition;

class WorkflowCompilerTest {
    private WorkflowCompiler compiler;

    @BeforeEach
    void setUp() {
        TaskType taskType = new TaskType("basic", 1);

        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder().register(TestHelpers.createBasicTestRegistration(taskType));

        TaskRegistry taskRegistry = taskRegistryBuilder.buildTaskRegistry();

        compiler = new WorkflowCompiler(taskRegistry, new TopologicalSorter(), new ReferenceCollector(), new TaskConditionCompiler(new ValueCompiler()));
    }

    @Test
    void compilesWorkflowWithExplicitDependency() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "input 2"));
        workflow.addDependency("task-1", "task-2");

        CompiledWorkflow compiledWorkflow = compiler.compile(workflow);

        List<String> topologicalOrder = compiledWorkflow.getTopologicalOrder();

        Map<String, Set<String>> predecessors = compiledWorkflow.getPredecessors();
        Map<String, Set<String>> successors = compiledWorkflow.getSuccessors();

        assertEquals("workflow-1", compiledWorkflow.getId());
        assertEquals(Set.of("task-1", "task-2"), compiledWorkflow.getCompiledTasks().keySet());

        assertEquals(Set.of(new Dependency("task-1", "task-2")), compiledWorkflow.getDependencies());

        assertEquals(Set.of(), predecessors.get("task-1"));
        assertEquals(Set.of("task-1"), predecessors.get("task-2"));

        assertEquals(Set.of("task-2"), successors.get("task-1"));
        assertEquals(Set.of(), successors.get("task-2"));

        assertEquals(Set.of("task-1"), compiledWorkflow.getRootTaskIds());

        assertTrue(topologicalOrder.indexOf("task-1") < topologicalOrder.indexOf("task-2"));
    }

    @Test
    void addsDependencyForOutputReference() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "{{task-1.exampleOutput}}"));

        CompiledWorkflow compiledWorkflow = compiler.compile(workflow);

        List<String> topologicalOrder = compiledWorkflow.getTopologicalOrder();

        assertEquals(Set.of(new Dependency("task-1", "task-2")), compiledWorkflow.getDependencies());
        assertEquals(Set.of("task-1"), compiledWorkflow.getPredecessors().get("task-2"));
        assertEquals(Set.of("task-2"), compiledWorkflow.getSuccessors().get("task-1"));
        assertEquals(Set.of("task-1"), compiledWorkflow.getRootTaskIds());

        assertTrue(topologicalOrder.indexOf("task-1") < topologicalOrder.indexOf("task-2"));
    }

    @Test
    void combinesExplicitAndReferencedDependenciesWithoutDuplicates() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "{{task-1.exampleOutput}}"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-3", "input 3"));

        workflow.addTask(
                new TaskDefinition(
                        "task-4",
                        new TaskType("basic", 1),
                        Map.of("exampleInput", "example text"),
                        RetryPolicy.none(),
                        new TaskCondition("{{task-3.exampleOutput}}", ConditionOperator.EQUALS, "example input executed"),
                        false
                )
        );

        workflow.addTask(
                new TaskDefinition(
                        "task-5",
                        new TaskType("basic", 1),
                        Map.of("exampleInput", "example text"),
                        RetryPolicy.none(),
                        new TaskCondition("example input executed", ConditionOperator.EQUALS, "{{task-2.exampleOutput}}"),
                        false
                )
        );

        workflow.addDependency("task-1", "task-3");

        CompiledWorkflow compiledWorkflow = compiler.compile(workflow);

        assertEquals(Set.of(new Dependency("task-1", "task-2"), new Dependency("task-1", "task-3"), new Dependency("task-3", "task-4"), new Dependency("task-2", "task-5")), compiledWorkflow.getDependencies());
        assertEquals(Set.of("task-1"), compiledWorkflow.getPredecessors().get("task-2"));
        assertEquals(Set.of("task-2", "task-3"), compiledWorkflow.getSuccessors().get("task-1"));
        assertEquals(Set.of("task-1"), compiledWorkflow.getPredecessors().get("task-3"));
        assertEquals(Set.of("task-4"), compiledWorkflow.getSuccessors().get("task-3"));
        assertEquals(Set.of("task-3"), compiledWorkflow.getPredecessors().get("task-4"));
        assertEquals(Set.of("task-2"), compiledWorkflow.getPredecessors().get("task-5"));
        assertEquals(Set.of("task-5"), compiledWorkflow.getSuccessors().get("task-2"));
    }

    @Test
    void throwsIfUnregisteredTaskType() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(new TaskDefinition("task-1", new TaskType("unregistered", 1), Map.of("exampleInput", "input 1"), RetryPolicy.none(), null, false));

        WorkflowCompilationException exception = assertThrows(WorkflowCompilationException.class, () -> compiler.compile(workflow));

        assertTrue(exception.getMessage().contains("not registered"));
    }

    @Test
    void throwsIfMissingPrerequisiteTask() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "input 2"));
        workflow.addDependency("task-1", "task-2");

        WorkflowCompilationException exception = assertThrows(WorkflowCompilationException.class, () -> compiler.compile(workflow));

        assertEquals("Dependency references missing prerequisite task 'task-1'", exception.getMessage());
    }

    @Test
    void throwsIfMissingDependentTask() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input-1"));
        workflow.addDependency("task-1", "task-2");

        WorkflowCompilationException exception = assertThrows(WorkflowCompilationException.class, () -> compiler.compile(workflow));

        assertEquals("Dependency references missing dependent task 'task-2'", exception.getMessage());
    }

    @Test
    void throwsIfTaskDependsOnSelf() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        workflow.addDependency("task-1", "task-1");

        WorkflowCompilationException exception = assertThrows(WorkflowCompilationException.class, () -> compiler.compile(workflow));

        assertEquals("Task 'task-1' cannot depend on itself", exception.getMessage());
    }

    @Test
    void rejectsDuplicateIdsWhenValidatingDefinitions() {
        Map<String, TaskDefinition> definitions = new LinkedHashMap<>();

        definitions.put("first-task-1", TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        definitions.put("task-2", TestHelpers.createBasicTaskWithInputField("task-1", "input 2"));

        WorkflowCompilationException exception = assertThrows(WorkflowCompilationException.class, () -> compiler.validateDefinitions(definitions));

        assertEquals("Duplicate task id: 'task-1'", exception.getMessage());
    }

    @Test
    void buildsEmptyDependencySetsForIndependentTasks() {
        Map<String, Map<String, Set<String>>> dependencySetMaps = compiler.buildDependencySetMaps(Set.of("task-1", "task-2"), Set.of());

        Map<String, Set<String>> predecessors = dependencySetMaps.get("predecessors");
        Map<String, Set<String>> successors = dependencySetMaps.get("successors");

        assertEquals(Set.of(), predecessors.get("task-1"));
        assertEquals(Set.of(), predecessors.get("task-2"));
        assertEquals(Set.of(), successors.get("task-1"));
        assertEquals(Set.of(), successors.get("task-2"));
    }

    @Test
    void dependencyMapsAndNestedSetsAreUnmodifiable() {
        Map<String, Map<String, Set<String>>> dependencySetMaps = compiler.buildDependencySetMaps(Set.of("task-1", "task-2"), Set.of(new Dependency("task-1", "task-2")));

        assertThrows(UnsupportedOperationException.class, () -> dependencySetMaps.get("predecessors").put("task-3", Set.of()));

        assertThrows(UnsupportedOperationException.class, () -> dependencySetMaps.get("predecessors").get("task-2").add("task-3"));
    }

    @Test
    void identifiesMultipleRootTasks() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "input 2"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-3", "input 3"));

        workflow.addDependency("task-1", "task-3");
        workflow.addDependency("task-2", "task-3");

        CompiledWorkflow compiledWorkflow = compiler.compile(workflow);

        assertEquals(Set.of("task-1", "task-2"), compiledWorkflow.getRootTaskIds());
    }

    @Test
    void identifiesEveryIndependentTaskAsRoot() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input 1"));
        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-2", "input 2"));

        CompiledWorkflow compiledWorkflow = compiler.compile(workflow);

        assertEquals(Set.of("task-1", "task-2"), compiledWorkflow.getRootTaskIds());
    }

    @Test
    void compiledRootTaskIdsAreUnmodifiable() {
        WorkflowDefinition workflow = new WorkflowDefinition("workflow-1");

        workflow.addTask(TestHelpers.createBasicTaskWithInputField("task-1", "input"));

        CompiledWorkflow compiledWorkflow = compiler.compile(workflow);

        assertThrows(UnsupportedOperationException.class, () -> compiledWorkflow.getRootTaskIds().add("task-2"));
    }
}