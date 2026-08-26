package workflow.engine.compilation;

import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

import workflow.engine.compilation.value.*;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;

public class ValueCompiler {
    private static final Pattern OUTPUT_REFERENCE_PATTERN = Pattern.compile("^\\{\\{\\s*([A-Za-z0-9_-]+)\\.([A-Za-z0-9_-]+)\\s*}}$");
    private static final Pattern TEMPLATE_REFERENCE_PATTERN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_-]+)\\.([A-Za-z0-9_-]+)\\s*}}");

    public CompiledValue compile(String inputPath, Object rawValue, ValueSchema valueSchema, TaskCompilationContext context) {
        if (inputPath == null) {
            throw new IllegalArgumentException("Input path cannot be null");
        }

        if (valueSchema == null) {
            throw new IllegalArgumentException("Value schema cannot be null");
        }

        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }

        String currentTaskId = context.getCurrentTaskId();

        if (valueSchema instanceof AnySchema) {
            return compileAny(inputPath, rawValue, valueSchema, context);
        } else if (rawValue == null) {
            return compileNull(inputPath, valueSchema, currentTaskId);
        } else if (rawValue instanceof String) {
            return compileString(inputPath, (String) rawValue, valueSchema, context);
        } else if (rawValue instanceof Map) {
            if (valueSchema instanceof ObjectSchema) {
                return compileObject(inputPath, (Map<?, ?>) rawValue, valueSchema, context);
            } else {
                throw new WorkflowCompilationException(inputPath + " has a map value but not an object schema");
            }
        } else if (rawValue instanceof List) {
            if (valueSchema instanceof ListSchema) {
                return compileList(inputPath, (List<?>) rawValue, valueSchema, context);
            } else {
                throw new WorkflowCompilationException(inputPath + " has a list value but not a list schema");
            }
        } else {
            return compileLiteral(inputPath, rawValue, valueSchema, currentTaskId);
        }
    }

    public Optional<OutputReference> parseOutputReference(String rawString) {
        Matcher outputReferenceMatcher = OUTPUT_REFERENCE_PATTERN.matcher(rawString);

        if (outputReferenceMatcher.matches()) {
            return Optional.of(new OutputReference(outputReferenceMatcher.group(1), outputReferenceMatcher.group(2)));
        } else {
            return Optional.empty();
        }
    }

    private CompiledValue compileNull(String inputPath, ValueSchema valueSchema, String currentTaskId) {
        if (!(valueSchema.isNullable())) {
            throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " cannot be null");
        }

        return new LiteralValue(null);
    }

    private CompiledValue compileString(String inputPath, String rawString, ValueSchema valueSchema, TaskCompilationContext context) {
        Matcher templateMatcher = TEMPLATE_REFERENCE_PATTERN.matcher(rawString);

        Optional<OutputReference> optionalRawOutputReference = parseOutputReference(rawString);

        if (optionalRawOutputReference.isPresent()) {
            OutputReference rawOutputReference = optionalRawOutputReference.get();

            OutputReference validatedOutputReference = compileReference(inputPath, rawOutputReference.getTaskId(), rawOutputReference.getOutputName(), valueSchema, context);

            return new OutputReferenceValue(validatedOutputReference);
        } else if (templateMatcher.find()) {
            if (!(valueSchema instanceof StringSchema)) {
                throw new WorkflowCompilationException("'" + inputPath + "' contains a template value but not a string schema");
            }

            return compileTemplate(inputPath, rawString, valueSchema, context);
        } else if (valueSchema instanceof StringSchema) {
            StringSchema stringSchema = (StringSchema) valueSchema;

            if ((stringSchema.isRestricted())) {
                if (!(stringSchema.getAllowedValues().contains(rawString))) {
                    throw new WorkflowCompilationException("'" + context.getCurrentTaskId() + "' " + inputPath + " contains a string value not in the set of allowed values");
                }
            }

            return new LiteralValue(rawString);
        } else if (valueSchema instanceof AnySchema) {
            AnySchema anySchema = (AnySchema) valueSchema;

            if ((anySchema.isRestricted())) {
                if (!(anySchema.getAllowedValues().contains(rawString))) {
                    throw new WorkflowCompilationException("'" + context.getCurrentTaskId() + "' " + inputPath + " contains a string value not in the set of allowed values");
                }
            }

            return new LiteralValue(rawString);
        } else {
            throw new WorkflowCompilationException("'" + inputPath + "' contains a string value but not a string schema");
        }
    }

    private ObjectValue compileObject(String inputPath, Map<?, ?> rawMap, ValueSchema valueSchema, TaskCompilationContext context) {
        ObjectSchema objectSchema = (ObjectSchema) valueSchema;

        String currentTaskId = context.getCurrentTaskId();;

        Map<String, CompiledValue> compiledFields = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            Object rawFieldName = entry.getKey();

            if (!(rawFieldName instanceof String)) {
                throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " contains an object field whose name is not a string");
            }

            String fieldName = (String) rawFieldName;

            if (fieldName.isBlank()) {
                throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " contains a blank object field name");
            }

            ValueSchema rawNestedValueSchema = objectSchema.getSchemaMap().get(fieldName);
            ValueSchema nestedValueSchema;

            String nestedPath = inputPath + "." + fieldName;

            if (rawNestedValueSchema != null) {
                nestedValueSchema = rawNestedValueSchema;
            } else if (objectSchema.getUnknownValuesSchema() != null) {
                nestedValueSchema = objectSchema.getUnknownValuesSchema();
            } else if (objectSchema.allowsUnknownValues()) {
                nestedValueSchema = AnySchema.open(true);
            } else {
                throw new WorkflowCompilationException("'" + currentTaskId + "' " + nestedPath + " is not an allowed field");
            }

            CompiledValue compiledChild = compile(nestedPath, entry.getValue(), nestedValueSchema, context);

            compiledFields.put(fieldName, compiledChild);
        }

        return new ObjectValue(compiledFields);
    }

    private ObjectValue compileAnyObject(String inputPath, Map<?, ?> rawMap, TaskCompilationContext context) {
        Map<String, CompiledValue> compiledFields = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            if (!(entry.getKey() instanceof String)) {
                throw new WorkflowCompilationException("'" + context.getCurrentTaskId() + "'" + inputPath + " contains an object field whose name is not a string");
            }

            String fieldName = (String) entry.getKey();

            CompiledValue compiledValue = compile(inputPath + "." + fieldName, entry.getValue(), AnySchema.open(true), context);

            compiledFields.put(fieldName, compiledValue);
        }

        return new ObjectValue(compiledFields);
    }

    private ListValue compileList(String inputPath, List<?> rawList, ValueSchema valueSchema, TaskCompilationContext context) {
        ListSchema listSchema = (ListSchema) valueSchema;

        ValueSchema elementSchema = listSchema.getElementSchema();

        if (elementSchema == null) {
            elementSchema = AnySchema.open(true);
        }

        List<CompiledValue> compiledElements = new ArrayList<>();

        for (int index = 0; index < rawList.size(); index++) {
            String elementPath = inputPath + "[" + index + "]";

            CompiledValue compiledElement = compile(elementPath, rawList.get(index), elementSchema, context);

            compiledElements.add(compiledElement);
        }

        return new ListValue(compiledElements);
    }

    private ListValue compileAnyList(String inputPath, List<?> rawList, TaskCompilationContext context) {
        List<CompiledValue> compiledElements = new ArrayList<>();

        for (int index = 0; index < rawList.size(); index++) {
            String elementPath = inputPath + "[" + index + "]";

            CompiledValue compiledElement = compile(elementPath, rawList.get(index), AnySchema.open(true), context);

            compiledElements.add(compiledElement);
        }

        return new ListValue(compiledElements);
    }

    private CompiledValue compileLiteral(String inputPath, Object rawValue, ValueSchema valueSchema, String currentTaskId) {
        if (rawValue instanceof Integer && valueSchema instanceof IntegerSchema) {
            Integer rawInteger = (Integer) rawValue;
            IntegerSchema integerSchema = (IntegerSchema) valueSchema;

            if ((integerSchema.isRestricted())) {
                if (!(integerSchema.getAllowedValues().contains(rawInteger))) {
                    throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " contains an integer value not in the set of allowed values");
                }
            }
        } else if (rawValue instanceof Number && valueSchema instanceof NumberSchema) {
            Number rawNumber = (Number) rawValue;
            NumberSchema numberSchema = (NumberSchema) valueSchema;

            if ((numberSchema.isRestricted())) {
                if (!(numberSchema.getAllowedValues().contains(rawNumber))) {
                    throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " contains a number value not in the set of allowed values");
                }
            }
        } else if (rawValue instanceof Boolean && valueSchema instanceof BooleanSchema) {
        } else if (valueSchema instanceof AnySchema) {
            AnySchema anySchema = (AnySchema) valueSchema;

            if ((anySchema.isRestricted())) {
                if (!(anySchema.getAllowedValues().contains(rawValue))) {
                    throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " contains an any value not in the set of allowed values");
                }
            }
        } else {
            throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " has a literal value field that does not match its schema");
        }

        return new LiteralValue(rawValue);
    }

    private TemplateValue compileTemplate(String inputPath, String rawValue, ValueSchema valueSchema, TaskCompilationContext context) {
        Matcher matcher =
                TEMPLATE_REFERENCE_PATTERN.matcher(rawValue);

        List<TemplatePart> parts = new ArrayList<>();

        int previousFindEnd = 0;

        while (matcher.find()) {
            if (matcher.start() > previousFindEnd) {
                String literalText = rawValue.substring(previousFindEnd, matcher.start());

                parts.add(new StringTemplatePart(literalText));
            }

            OutputReference outputReference = compileTemplateReference(inputPath, matcher.group(1), matcher.group(2), context);

            parts.add(new OutputReferenceTemplatePart(outputReference)
            );

            previousFindEnd = matcher.end();
        }

        if (previousFindEnd < rawValue.length()) {
            String remaining = rawValue.substring(previousFindEnd);
            parts.add(new StringTemplatePart(remaining));
        }

        return new TemplateValue(parts);
    }

    private OutputReference compileReference(String inputPath, String referencedTaskId, String outputName, ValueSchema valueSchema, TaskCompilationContext context) {
        String currentTaskId = context.getCurrentTaskId();

        if (!(context.containsTask(referencedTaskId))) {
            throw new WorkflowCompilationException("Task referenced by " + "'" + currentTaskId + "' " + inputPath + " does not exist: " + referencedTaskId);
        }

        if (context.getCurrentTaskId().equals(referencedTaskId)) {
            throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " cannot reference an output from its own task");
        }

        TaskType referencedTaskType = context.getTaskDefinition(referencedTaskId).getType();
        ValueSchema referencedTaskOutputSchema = context.getTaskRegistry().getRegistration(referencedTaskType).getOutputSchema().getSchemaMap().get(outputName);

        if (referencedTaskOutputSchema == null) {
            throw new WorkflowCompilationException("Task '" + referencedTaskId + "' does not have an output named '" + outputName + "'");
        }

        if (!(isSchemaCompatible(valueSchema, referencedTaskOutputSchema))) {
            throw new WorkflowCompilationException("Schema of field '" + inputPath + "' is not compatible with schema of referenced field '" + referencedTaskId + "." + outputName + "'");
        }

        return new OutputReference(referencedTaskId, outputName);
    }

    private OutputReference compileTemplateReference(String inputPath, String referencedTaskId, String outputName, TaskCompilationContext context) {
        String currentTaskId = context.getCurrentTaskId();

        if (!(context.containsTask(referencedTaskId))) {
            throw new WorkflowCompilationException("Task referenced by '" + currentTaskId + "' " + inputPath + " does not exist: " + referencedTaskId);
        }

        if (currentTaskId.equals(referencedTaskId)) {
            throw new WorkflowCompilationException("'" + currentTaskId + "' " + inputPath + " cannot reference an output from its own task");
        }

        TaskType referencedTaskType = context.getTaskDefinition(referencedTaskId).getType();

        TaskTypeRegistration<?, ?> registration = context.getTaskRegistry().getRegistration(referencedTaskType);

        ValueSchema outputSchema = registration.getOutputSchema().getSchemaMap().get(outputName);

        if (outputSchema == null) {
            throw new WorkflowCompilationException("Task '" + referencedTaskId + "' does not have an output named '" + outputName + "'");
        }

        if (!(outputSchema instanceof StringSchema || outputSchema instanceof IntegerSchema
                || outputSchema instanceof NumberSchema || outputSchema instanceof BooleanSchema
                || outputSchema instanceof AnySchema)) {
            throw new WorkflowCompilationException("Schema of output '" + referencedTaskId + "." + outputName + "' is not compatible with template reference");
        }

        return new OutputReference(referencedTaskId, outputName);
    }

    private CompiledValue compileAny(String inputPath, Object rawValue, ValueSchema valueSchema, TaskCompilationContext context) {
        if (rawValue == null) {
            return compileNull(inputPath, valueSchema, context.getCurrentTaskId());
        } else if (rawValue instanceof String) {
            return compileString(inputPath, (String) rawValue, valueSchema, context);
        } else if (rawValue instanceof Map) {
            return compileAnyObject(inputPath, (Map<?, ?>) rawValue, context);
        } else if (rawValue instanceof List) {
            return compileAnyList(inputPath, (List<?>) rawValue, context);
        } else {
            return compileLiteral(inputPath, rawValue, valueSchema, context.getCurrentTaskId());
        }
    }

    private boolean isSchemaCompatible(ValueSchema inputSchema, ValueSchema outputSchema) {
        if (inputSchema == null) {
            throw new IllegalArgumentException("Input schema cannot be null");
        }

        if (outputSchema == null) {
            throw new IllegalArgumentException("Output schema cannot be null");
        }

        if (inputSchema instanceof StringSchema && outputSchema instanceof StringSchema) {
            return true;
        } else if (inputSchema instanceof IntegerSchema && outputSchema instanceof IntegerSchema) {
            return true;
        } else if (inputSchema instanceof BooleanSchema && outputSchema instanceof BooleanSchema) {
            return true;
        } else if (inputSchema instanceof AnySchema) {
            return true;
        } else if (inputSchema instanceof NumberSchema && (outputSchema instanceof NumberSchema || outputSchema instanceof IntegerSchema)) {
            return true;
        } else if (inputSchema instanceof ListSchema && outputSchema instanceof ListSchema) {
            ValueSchema inputElementSchema = ((ListSchema) inputSchema).getElementSchema();
            ValueSchema outputElementSchema = ((ListSchema) outputSchema).getElementSchema();

            if (inputElementSchema == null) {
                inputElementSchema = AnySchema.open(true);
            }

            if (outputElementSchema == null) {
                outputElementSchema = AnySchema.open(true);
            }

            return isSchemaCompatible(inputElementSchema, outputElementSchema);
        } else if (inputSchema instanceof ObjectSchema && outputSchema instanceof ObjectSchema) {
            for (Map.Entry<String, ValueSchema> entry : ((ObjectSchema) inputSchema).getSchemaMap().entrySet()) {
                String fieldName = entry.getKey();

                ValueSchema targetSchema = entry.getValue();
                ValueSchema sourceSchema = ((ObjectSchema) outputSchema).getSchemaMap().get(fieldName);

                if (sourceSchema == null) {
                    if (!(targetSchema.isNullable())) {
                        return false;
                    }

                    continue;
                }

                if (!(isSchemaCompatible(targetSchema, sourceSchema))) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }
}