package workflow.engine.resolution;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.OutputReference;
import workflow.engine.compilation.value.LiteralValue;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.compilation.value.OutputReferenceValue;
import workflow.engine.compilation.value.ListValue;
import workflow.engine.compilation.value.TemplateValue;
import workflow.engine.compilation.value.StringTemplatePart;
import workflow.engine.compilation.value.OutputReferenceTemplatePart;
import workflow.engine.resolution.TaskInputResolver;
import workflow.engine.resolution.TaskOutputProvider;

class TaskInputResolverTest {
    private TaskOutputProvider taskOutputProvider;
    private TaskInputResolver resolver;

    @BeforeEach
    void setUp() {
        taskOutputProvider = mock(TaskOutputProvider.class);
        resolver = new TaskInputResolver(taskOutputProvider);
    }

    @Test
    void resolvesNestedLiteralsReferencesAndLists() {
        when(taskOutputProvider.getOutput("workflow-run-1", "task-1")).thenReturn(Map.of("text", "example text", "number", 3));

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

        Map<String, Object> resolved = resolver.resolve(input, "workflow-run-1");

        assertEquals("example text", resolved.get("text"));
        assertEquals(List.of("literal", 3), ((Map<?, ?>) resolved.get("nestedMap")).get("valuesList"));
        assertThrows(UnsupportedOperationException.class, () -> resolved.put("new field", "new value"));
    }

    @Test
    void resolvesTemplateUsingLiteralTextAndOutput() {
        when(taskOutputProvider.getOutput("workflow-run-1", "task-1")).thenReturn(Map.of("text", "example text"));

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

        Map<String, Object> resolved = resolver.resolve(input, "workflow-run-1");
        assertEquals("string before example text string after", resolved.get("templateValue"));
    }

    @Test
    void rejectsReferenceToTaskThatDidNotSucceed() {
        when(taskOutputProvider.getOutput("workflow-run-1", "task-1")).thenThrow(new IllegalStateException("Referenced task did not succeed: task-1"));

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "text", new OutputReferenceValue(new OutputReference("task-1", "text"))
                        )
                )
        );

        assertThrows(IllegalStateException.class, () -> resolver.resolve(input, "workflow-run-1"));
    }

    @Test
    void rejectsMissingReferencedOutputField() {
        when(taskOutputProvider.getOutput("workflow-run-1", "task-1")).thenReturn(Map.of("text", "example text"));

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "text",
                                new OutputReferenceValue(
                                        new OutputReference(
                                                "task-1",
                                                "unknown output name"
                                        )
                                )
                        )
                )
        );

        assertThrows(IllegalStateException.class, () -> resolver.resolve(input, "workflow-run-1"));
    }

    @Test
    void rejectsNullOutputInsideTemplate() {
        Map<String, Object> output = new HashMap<>();
        output.put("text", null);

        when(taskOutputProvider.getOutput("workflow-run-1", "task-1")).thenReturn(output);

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

        assertThrows(IllegalStateException.class, () -> resolver.resolve(input, "workflow-run-1"));
    }

    @Test
    void rejectsNullOutputProvider() {
        assertThrows(IllegalArgumentException.class, () -> new TaskInputResolver(null));
    }

    @Test
    void rejectsNullAndBlankArguments() {
        String workflowRunId = "workflow-run-1";
        CompiledTaskInput input = new CompiledTaskInput(new ObjectValue(Map.of()));

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve((CompiledTaskInput) null, workflowRunId));
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(input, null));
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(input, " "));
    }
}