package engine.execution;

import java.util.Map;
import java.util.List;

import engine.compilation.value.*;

public class OutputValidator {
    public void validate(String outputPath, Object value, ValueSchema outputSchema) {
        if (value == null || value.equals(Map.of()) || value.equals(List.of())) {
            if (!(outputSchema.isNullable())) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has a null value but not a nullable field");
            }

            return;
        } else if (outputSchema instanceof StringSchema) {
            if (!(value instanceof String)) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has a string schema but not a string value");
            }

            return;
        } else if (outputSchema instanceof IntegerSchema) {
            if (!(value instanceof Integer)) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has an integer schema but not an integer value");
            }

            return;
        } else if (outputSchema instanceof NumberSchema) {
            if (!(value instanceof Number)) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has a number schema but not a number value");
            }

            return;
        } else if (outputSchema instanceof BooleanSchema) {
            if (!(value instanceof Boolean)) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has a boolean schema but not a boolean value");
            }

            return;
        } else if (outputSchema instanceof AnySchema) {
            return;
        } else if (outputSchema instanceof ListSchema) {
            if (!(value instanceof List)) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has a list schema but not a list value");
            }

            List<?> listValue = (List<?>) value;

            ValueSchema elementSchema = ((ListSchema) outputSchema).getElementSchema();

            if (elementSchema == null) {
                elementSchema = AnySchema.open(true);
            }

            for (int index = 0; index < listValue.size(); index++) {
                validate(outputPath + "[" + index + "]", listValue.get(index), elementSchema);
            }
        } else if (outputSchema instanceof ObjectSchema) {
            if (!(value instanceof Map)) {
                throw new WorkflowExecutionException("Output field " + outputPath + " has an object schema but not a map value");
            }

            Map<?, ?> mapValue = (Map<?, ?>) value;

            for (Map.Entry entry : mapValue.entrySet()) {
                Object rawFieldName = entry.getKey();

                if (!(rawFieldName instanceof String)) {
                    throw new WorkflowExecutionException("Map output '" + outputPath + "' contains a non-string field name");
                }

                String fieldName = (String) rawFieldName;

                ObjectSchema objectSchema = (ObjectSchema) outputSchema;

                ValueSchema rawFieldValueSchema = ((ObjectSchema) outputSchema).getSchemaMap().get(fieldName);

                ValueSchema fieldValueSchema;

                if (rawFieldValueSchema != null) {
                    fieldValueSchema = rawFieldValueSchema;
                } else if (objectSchema.allowsUnknownValues()) {
                    fieldValueSchema = objectSchema.getUnknownValuesSchema();
                } else {
                    throw new WorkflowExecutionException("Output field '" + outputPath + "." + fieldName + "' is not declared in the output's schema");
                }

                validate(outputPath + "." + fieldName, entry.getValue(), fieldValueSchema);
            }

            return;
        }
    }
}