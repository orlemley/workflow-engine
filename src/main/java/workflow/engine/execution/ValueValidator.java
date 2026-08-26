package workflow.engine.execution;

import java.util.Map;
import java.util.List;

import workflow.engine.compilation.value.*;

public class ValueValidator {
    public void validate(String valuePath, Object value, ValueSchema valueSchema) {
        if (valuePath == null || valuePath.isBlank()) {
            throw new IllegalArgumentException("Value path cannot be null or blank");
        }

        if (valueSchema == null) {
            throw new IllegalArgumentException("Value schema cannot be null");
        }

        if (value == null) {
            if (!(valueSchema.isNullable())) {
                throw new WorkflowExecutionException("Field " + valuePath + " has a null value but not a nullable field");
            }

            return;
        } else if (valueSchema instanceof StringSchema) {
            if (!(value instanceof String)) {
                throw new WorkflowExecutionException("Field " + valuePath + " has a string schema but not a string value");
            }

            String stringValue = (String) value;

            StringSchema stringSchema = (StringSchema) valueSchema;

            if (stringSchema.isRestricted() && !stringSchema.getAllowedValues().contains(stringValue)) {
                throw new WorkflowExecutionException("Field '" + valuePath + "' contains a value outside the allowed values: " + stringSchema.getAllowedValues());
            }

            return;
        } else if (valueSchema instanceof IntegerSchema) {
            if (!(value instanceof Integer)) {
                throw new WorkflowExecutionException("Field " + valuePath + " has an integer schema but not an integer value");
            }

            Integer integerValue = (Integer) value;

            IntegerSchema integerSchema = (IntegerSchema) valueSchema;

            if (integerSchema.isRestricted() && !integerSchema.getAllowedValues().contains(integerValue)) {
                throw new WorkflowExecutionException("Field '" + valuePath + "' contains a value outside the allowed values: " + integerSchema.getAllowedValues());
            }

            return;
        } else if (valueSchema instanceof NumberSchema) {
            if (!(value instanceof Number)) {
                throw new WorkflowExecutionException("Field " + valuePath + " has a number schema but not a number value");
            }

            Number numberValue = (Number) value;

            NumberSchema numberSchema = (NumberSchema) valueSchema;

            if (numberSchema.isRestricted() && !numberSchema.getAllowedValues().contains(numberValue)) {
                throw new WorkflowExecutionException("Field '" + valuePath + "' contains a value outside the allowed values: " + numberSchema.getAllowedValues());
            }

            return;
        } else if (valueSchema instanceof BooleanSchema) {
            if (!(value instanceof Boolean)) {
                throw new WorkflowExecutionException("Field " + valuePath + " has a boolean schema but not a boolean value");
            }

            return;
        } else if (valueSchema instanceof AnySchema) {
            AnySchema anySchema = (AnySchema) valueSchema;

            if (anySchema.isRestricted() && !anySchema.getAllowedValues().contains(value)) {
                throw new WorkflowExecutionException("Field '" + valuePath + "' contains a value outside the allowed values: " + anySchema.getAllowedValues());
            }

            return;
        } else if (valueSchema instanceof ListSchema) {
            if (!(value instanceof List)) {
                throw new WorkflowExecutionException("Field " + valuePath + " has a list schema but not a list value");
            }

            List<?> listValue = (List<?>) value;

            ValueSchema elementSchema = ((ListSchema) valueSchema).getElementSchema();

            if (elementSchema == null) {
                elementSchema = AnySchema.open(true);
            }

            for (int index = 0; index < listValue.size(); index++) {
                validate(valuePath + "[" + index + "]", listValue.get(index), elementSchema);
            }
        } else if (valueSchema instanceof ObjectSchema) {
            if (!(value instanceof Map)) {
                throw new WorkflowExecutionException("Field " + valuePath + " has an object schema but not a map value");
            }

            Map<?, ?> mapValue = (Map<?, ?>) value;

            ObjectSchema objectSchema = (ObjectSchema) valueSchema;
            Map<String, ValueSchema> schemaMap = objectSchema.getSchemaMap();

            for (Map.Entry<?,?> entry : mapValue.entrySet()) {
                Object rawFieldName = entry.getKey();

                if (!(rawFieldName instanceof String)) {
                    throw new WorkflowExecutionException("Map value '" + valuePath + "' contains a non-string field name");
                }

                String fieldName = (String) rawFieldName;

                ValueSchema rawFieldValueSchema = schemaMap.get(fieldName);

                ValueSchema fieldValueSchema;

                if (rawFieldValueSchema != null) {
                    fieldValueSchema = rawFieldValueSchema;
                } else if (objectSchema.allowsUnknownValues()) {
                    fieldValueSchema = objectSchema.getUnknownValuesSchema();

                    if (fieldValueSchema == null) {
                        fieldValueSchema = AnySchema.open(true);
                    }
                } else {
                    throw new WorkflowExecutionException("Field '" + valuePath + "." + fieldName + "' is not declared in the value's schema");
                }

                validate(valuePath + "." + fieldName, entry.getValue(), fieldValueSchema);
            }

            for (Map.Entry<String, ValueSchema> schemaEntry : objectSchema.getSchemaMap().entrySet()) {
                String fieldName = schemaEntry.getKey();
                ValueSchema fieldValueSchema = schemaEntry.getValue();

                if (!(mapValue.containsKey(fieldName)) && !(fieldValueSchema.isNullable())) {
                    throw new WorkflowExecutionException("Required field '" + valuePath + "." + fieldName + "' is missing");
                }
            }

            return;
        } else {
            throw new IllegalStateException("Unsupported value schema type: " + valueSchema.getClass().getName());
        }
    }
}