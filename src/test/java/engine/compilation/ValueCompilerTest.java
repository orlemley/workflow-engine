package engine.compilation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.compilation.value.*;
import engine.policy.RetryPolicy;
import engine.task.TaskRegistry;
import engine.task.TaskType;
import engine.workflow.TaskDefinition;


class ValueCompilerTest {
    private final ValueCompiler compiler = new ValueCompiler();

    @Test
    void compilesLiteralString() {
        CompiledValue value = compiler.compile("task-1.input.text", "example text", StringSchema.open(false), createTestContext("task-1", List.of("task-2")));

        assertInstanceOf(LiteralValue.class, value);
        assertEquals("example text", ((LiteralValue) value).getValue());
    }

    @Test
    void compilesOutputReference() {
        CompiledValue value = compiler.compile("task-1.input.text", "{{ task-2.text }}", StringSchema.open(false), createTestContext("task-1", List.of("task-2")));

        OutputReferenceValue outputReferenceValue = assertInstanceOf(OutputReferenceValue.class, value);
        assertEquals(new OutputReference("task-2", "text"), outputReferenceValue.getOutputReference());
    }

    @Test
    void compilesTemplateIntoLiteralAndReferenceParts() {
        CompiledValue value = compiler.compile("task-1.input.text", "before string {{task-2.text}} after string", StringSchema.open(false), createTestContext("task-1", List.of("task-2")));

        TemplateValue templateValue = assertInstanceOf(TemplateValue.class, value);
        assertEquals(3, templateValue.getTemplateParts().size());
        assertEquals("before string ", (((StringTemplatePart) templateValue.getTemplateParts().get(0))).getText());
        assertEquals(new OutputReference("task-2", "text"), (((OutputReferenceTemplatePart) templateValue.getTemplateParts().get(1))).getOutputReference());
        assertEquals(" after string", (((StringTemplatePart) templateValue.getTemplateParts().get(2))).getText());
    }

    @Test
    void compilesMapAndList() {
        ObjectSchema schema = ObjectSchema.restricted(
                Map.of(
                        "numbers-list", new ListSchema(IntegerSchema.open(false), false)
                ),
                false
        );

        CompiledValue value = compiler.compile("task-1.input", Map.of("numbers-list", List.of(1, 2)), schema, createTestContext("task-1", List.of()));

        ObjectValue objectValue = assertInstanceOf(ObjectValue.class, value);
        ListValue listValue = assertInstanceOf(ListValue.class, objectValue.getFields().get("numbers-list"));
        assertInstanceOf(LiteralValue.class, listValue.getValues().get(0));
        assertInstanceOf(LiteralValue.class, listValue.getValues().get(1));
        assertEquals(1, ((LiteralValue) listValue.getValues().get(0)).getValue());
        assertEquals(2, ((LiteralValue) listValue.getValues().get(1)).getValue());
    }

    @Test
    void throwsIfNullForNonNullableSchema() {
        WorkflowCompilationException exception = assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.text", null, StringSchema.open(false), createTestContext("task-1", List.of())));

        assertTrue(exception.getMessage().contains("task-1.input.text cannot be null"));
    }

    @Test
    void allowsNullForNullableSchema() {
        LiteralValue value = assertInstanceOf(LiteralValue.class, compiler.compile("task-1.input.text", null, StringSchema.open(true), createTestContext("tas-1k", List.of())));

        assertNull(value.getValue());
    }

    @Test
    void throwsIfSchemaTypeMismatch() {
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.text", "example text", IntegerSchema.open(false), createTestContext("task-1", List.of())));
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.text", Map.of("text", "example text"), StringSchema.open(false), createTestContext("task-1", List.of())));
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.text", List.of("example text"), StringSchema.open(false), createTestContext("task-1", List.of())));
    }

    @Test
    void enforcesRestrictedValues() {
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.mode", "delete", StringSchema.restricted(Set.of("write", "append"), false), createTestContext("task-1", List.of())));
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.number", 3, IntegerSchema.restricted(Set.of(1, 2), false), createTestContext("task-1", List.of())));
    }

    @Test
    void throwsIfUnknownObjectFieldWhenRestricted() {
        ObjectSchema schema = ObjectSchema.restricted(Map.of("text", StringSchema.open(false)), false);

        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input", Map.of("unknown", "example text"), schema, createTestContext("task-1", List.of())));
    }

    @Test
    void usesUnknownValueSchemaForOpenObject() {
        ObjectSchema schema = ObjectSchema.open(Map.of(), IntegerSchema.open(false), false);

        ObjectValue value = assertInstanceOf(ObjectValue.class, compiler.compile("task.input", Map.of("number", 3), schema, createTestContext("task-1", List.of())));

        assertEquals(3, ((LiteralValue) value.getFields().get("number")).getValue());
    }

    @Test
    void throwsIfsSelfReferenceOrMissingTaskReference() {
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.text", "{{task-1.output}}", StringSchema.open(false), createTestContext("task-1", List.of())));
        assertThrows(WorkflowCompilationException.class, () -> compiler.compile("task-1.input.text", "{{unknown-task.output}}", StringSchema.open(false), createTestContext("task", List.of())));
    }

    private TaskCompilationContext createTestContext(String currentTaskId, List<String> otherTaskIds) {
        TaskType type = new TaskType("test", 1);

        Map<String, TaskDefinition> definitions = new java.util.LinkedHashMap<>();

        definitions.put(currentTaskId, new TaskDefinition(currentTaskId, type, Map.of(), RetryPolicy.none()));

        for (String taskId : otherTaskIds) {
            definitions.put(taskId, new TaskDefinition(taskId, type, Map.of(), RetryPolicy.none()));
        }

        return new TaskCompilationContext(currentTaskId, definitions, new TaskRegistry(Map.of()));
    }
}