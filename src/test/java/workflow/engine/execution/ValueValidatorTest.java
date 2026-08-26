package workflow.engine.execution;

import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.*;
import workflow.engine.execution.ValueValidator;
import workflow.engine.execution.WorkflowExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;

class ValueValidatorTest {
    private final ValueValidator validator = new ValueValidator();

    @Test
    void doesNotThrowIfStringForStringSchema() {
        assertDoesNotThrow(() -> validator.validate("task-1.output.text", "example text", StringSchema.open(false)));
    }

    @Test
    void throwsIfNonStringForStringSchema() {
        WorkflowExecutionException exception = assertThrows(WorkflowExecutionException.class, () -> validator.validate("task-1.output.text", 3, StringSchema.open(false)));

        assertTrue(exception.getMessage().contains("has a string schema but not a string value"));
    }

    @Test
    void doesNotThrowIfNullForNullableSchema() {
        assertDoesNotThrow(() -> validator.validate("task-1.output.text", null, StringSchema.open(true)));
    }

    @Test
    void throwsIfNullForNonNullableSchema() {
        assertThrows(WorkflowExecutionException.class, () -> validator.validate("task-1.output.text", null, StringSchema.open(false)));
    }

    @Test
    void validatesListWithMultipleElements() {
        ListSchema schema = new ListSchema(IntegerSchema.open(false), false);

        assertDoesNotThrow(() -> validator.validate("task-1.output.numbers", List.of(1, 2, 3), schema));
    }

    @Test
    void exceptionMentionsInvalidListElementPath() {
        ListSchema schema = new ListSchema(IntegerSchema.open(false), false);

        WorkflowExecutionException exception = assertThrows(WorkflowExecutionException.class, () -> validator.validate("task-1.output.numbers", List.of(1, "example text", 3), schema));

        assertTrue(exception.getMessage().contains("task-1.output.numbers[1]"));
    }

    @Test
    void validatesObjectWithMultipleElements() {
        ObjectSchema schema = ObjectSchema.restricted(
                Map.of(
                        "text", StringSchema.open(false),
                        "boolean", new BooleanSchema(false)
                ),
                false
        );

        Map<String, Object> output = Map.of(
                "text", "example text",
                "boolean", true
        );

        assertDoesNotThrow(() -> validator.validate("task-1.output", output, schema));
    }

    @Test
    void throwsIfUnknownObjectField() {
        ObjectSchema schema = ObjectSchema.restricted(
                Map.of(
                        "text", StringSchema.open(false)
                ),
                false
        );

        Map<String, Object> output = Map.of(
                "text", "example text",
                "number", 3
        );

        WorkflowExecutionException exception = assertThrows(WorkflowExecutionException.class, () -> validator.validate("task-1.output", output, schema));

        assertTrue(exception.getMessage().contains("task-1.output.number"));
    }

    @Test
    void throwsIfNonStringObjectKey() {
        ObjectSchema schema = ObjectSchema.open(
                Map.of(),
                AnySchema.open(true),
                false
        );

        Map<Object, Object> output = Map.of(
                3, "example text"
        );

        assertThrows(WorkflowExecutionException.class, () -> validator.validate("task-1.output", output, schema));
    }

    @Test
    void throwsIfMissingRequiredObjectField() {
        ObjectSchema schema = ObjectSchema.restricted(
                Map.of(
                        "text",
                        StringSchema.open(false)
                ),
                false
        );

        assertThrows(WorkflowExecutionException.class, () -> validator.validate("task-1.output", Map.of(), schema));
    }
}