package engine.resolution;

import java.util.List;
import java.util.Map;
import engine.execution.TaskExecutionResult;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.compilation.CompiledTaskInput;
import engine.compilation.OutputReference;
import engine.compilation.value.LiteralValue;
import engine.compilation.value.ObjectValue;
import engine.compilation.value.OutputReferenceValue;
import engine.compilation.value.ListValue;
import engine.compilation.value.TemplateValue;
import engine.compilation.value.StringTemplatePart;
import engine.compilation.value.OutputReferenceTemplatePart;
import engine.state.WorkflowState;
import engine.support.TestHelpers;

class TaskInputResolverTest {
    private final TaskInputResolver resolver = new TaskInputResolver();

    @Test
    void resolvesNestedLiteralsReferencesAndLists() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();

        workflowState.markReady("task-1");
        workflowState.markRunning("task-1");
        workflowState.markFinalState(TaskExecutionResult.success("task-1", Map.of("text", "example text", "number", 3), 1));

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "text", new OutputReferenceValue(new OutputReference("task-1", "text")),
                                "nestedMap", new ObjectValue(
                                        Map.of(
                                                "valuesList", new ListValue(
                                                        List.of(
                                                                new LiteralValue("literal"),
                                                                new OutputReferenceValue(new OutputReference("task-1", "number"))
                                                        )
                                                )
                                        )
                                )
                        )
                )
        );

        Map<String, Object> resolved = resolver.resolve(input, workflowState);

        assertEquals("example text", resolved.get("text"));
        assertEquals(List.of("literal", 3), ((Map<?, ?>) resolved.get("nestedMap")).get("valuesList"));
        assertThrows(UnsupportedOperationException.class, () -> resolved.put("new field", "new value"));
    }

    @Test
    void resolvesTemplateUsingLiteralTextAndOutput() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();

        workflowState.markReady("task-1");
        workflowState.markRunning("task-1");
        workflowState.markFinalState(TaskExecutionResult.success("task-1", Map.of("text", "example text"), 1));

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "templateValue", new TemplateValue(
                                        List.of(
                                                new StringTemplatePart("string before "),
                                                new OutputReferenceTemplatePart(new OutputReference("task-1", "text")),
                                                new StringTemplatePart(" string after")
                ))
        )));

        Map<String, Object> resolved = resolver.resolve(input, workflowState);
        assertEquals("string before example text string after", resolved.get("templateValue"));
    }

    @Test
    void rejectsReferenceToTaskThatDidNotSucceed() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();

        workflowState.markReady("task-1");
        workflowState.markRunning("task-1");
        workflowState.markFinalState(TaskExecutionResult.failure("task-1", 1, new RuntimeException("failed")));

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "text", new OutputReferenceValue(new OutputReference("task-1", "text"))
                        )
                )
        );

        assertThrows(IllegalStateException.class, () -> resolver.resolve(input, workflowState));
    }

    @Test
    void rejectsNullArguments() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();
        CompiledTaskInput input = new CompiledTaskInput(new ObjectValue(Map.of()));

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(null, workflowState));
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(input, null));
    }
}
