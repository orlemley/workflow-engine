package workflow.engine.resolution;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.OutputReference;
import workflow.engine.compilation.value.CompiledValue;
import workflow.engine.compilation.value.LiteralValue;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.compilation.value.ListValue;
import workflow.engine.compilation.value.OutputReferenceValue;
import workflow.engine.compilation.value.TemplateValue;
import workflow.engine.compilation.value.TemplatePart;
import workflow.engine.compilation.value.StringTemplatePart;
import workflow.engine.compilation.value.OutputReferenceTemplatePart;

public class TaskInputResolver {
    private final TaskOutputProvider taskOutputProvider;

    public TaskInputResolver(TaskOutputProvider taskOutputProvider) {
        if (taskOutputProvider == null) {
            throw new IllegalArgumentException("Task output provider cannot be null");
        }

        this.taskOutputProvider = taskOutputProvider;
    }

    public Map<String, Object> resolve(CompiledTaskInput taskInput, String workflowRunId) {
        if (taskInput == null) {
            throw new IllegalArgumentException("Task input cannot be null");
        }

        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        Object rawResolvedValue = resolveValue(taskInput.getInputRoot(), taskOutputProvider, workflowRunId);

        if (!(rawResolvedValue instanceof Map)) {
            throw new IllegalStateException("Compiled task input root did not resolve to a map");
        }

        Map<?, ?> mapResolvedValue = (Map<?, ?>) rawResolvedValue;

        Map<String, Object> resolvedValue = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : mapResolvedValue.entrySet()) {
            Object rawFieldName = entry.getKey();

            if (!(rawFieldName instanceof String)) {
                throw new IllegalStateException("Resolved task input contains a non-string key");
            }

            String fieldName = (String) rawFieldName;

            resolvedValue.put(fieldName, entry.getValue());
        }

        return Collections.unmodifiableMap(new LinkedHashMap<>(resolvedValue));
    }

    public Object resolve(CompiledValue value, String workflowRunId) {
        if (value == null) {
            throw new IllegalArgumentException("Compiled value cannot be null");
        }

        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        return resolveValue(value, taskOutputProvider, workflowRunId);
    }

    private Object resolveValue(CompiledValue value, TaskOutputProvider taskOutputProvider, String workflowRunId) {
        if (value instanceof LiteralValue) {
            LiteralValue literalValue = (LiteralValue) value;
            return literalValue.getValue();
        } else if (value instanceof OutputReferenceValue) {
            OutputReferenceValue outputReferenceValue = (OutputReferenceValue) value;
            OutputReference outputReference = outputReferenceValue.getOutputReference();

            String referencedTaskId = outputReference.getTaskId();

            Map<String, Object> outputMap = taskOutputProvider.getOutput(workflowRunId, referencedTaskId);

            String outputName = outputReference.getOutputName();

            if (!(outputMap.containsKey(outputName))) {
                throw new IllegalStateException("Task '" + referencedTaskId + "' does not contain a field named '" + outputName + "'");
            }

            return outputMap.get(outputReference.getOutputName());
        } else if (value instanceof TemplateValue) {
            return resolveTemplate((TemplateValue) value, taskOutputProvider, workflowRunId);
        } else if (value instanceof ObjectValue) {
            return resolveObject((ObjectValue) value, taskOutputProvider, workflowRunId);
        } else if (value instanceof ListValue) {
            return resolveList((ListValue) value, taskOutputProvider, workflowRunId);
        } else {
            throw new IllegalArgumentException("Compiled value was not a valid compiled value type");
        }
    }

    private Map<String, Object> resolveObject(ObjectValue objectValue, TaskOutputProvider taskOutputProvider, String workflowRunId) {
        Map<String, Object> resolvedMap = new LinkedHashMap<>();

        for (Map.Entry<String, CompiledValue> entry : objectValue.getFields().entrySet()) {
            resolvedMap.put(entry.getKey(), resolveValue(entry.getValue(), taskOutputProvider, workflowRunId));
        }

        return Collections.unmodifiableMap(new LinkedHashMap<>(resolvedMap));
    }

    private List<Object> resolveList(ListValue listValue, TaskOutputProvider taskOutputProvider, String workflowRunId) {
        List<CompiledValue> listValues = listValue.getValues();

        List<Object> resolvedList = new ArrayList<>(listValues.size());

        for (CompiledValue element : listValues) {
            resolvedList.add(resolveValue(element, taskOutputProvider, workflowRunId));
        }

        // Do not use List.copyOf(resolvedList) because it does not allow null arguments, but resolvedList could have intentionally null elements
        return Collections.unmodifiableList(new ArrayList<>(resolvedList));
    }

    private String resolveTemplate(TemplateValue template, TaskOutputProvider taskOutputProvider, String workflowRunId) {
        StringBuilder resolvedTemplate = new StringBuilder();

        for (TemplatePart templatePart : template.getTemplateParts()) {
            if (templatePart instanceof StringTemplatePart) {
                StringTemplatePart stringTemplatePart = (StringTemplatePart) templatePart;
                resolvedTemplate.append(stringTemplatePart.getText());
            } else if (templatePart instanceof OutputReferenceTemplatePart) {
                OutputReferenceTemplatePart outputReferenceTemplatePart = (OutputReferenceTemplatePart) templatePart;
                OutputReference outputReference = outputReferenceTemplatePart.getOutputReference();

                String referencedTaskId = outputReference.getTaskId();

                Map<String, Object> outputMap = taskOutputProvider.getOutput(workflowRunId, referencedTaskId);

                if (!(outputMap.containsKey(outputReference.getOutputName()))) {
                    throw new IllegalStateException("Task '" + referencedTaskId + "' does not contain output '" + outputReference.getOutputName() + "'");
                }

                Object output = outputMap.get(outputReference.getOutputName());

                if (output == null) {
                    throw new IllegalStateException("Cannot resolve null output '" + referencedTaskId + "." + outputReference.getOutputName() + "' into a string template");
                }

                resolvedTemplate.append(output);
            }
        }

        return resolvedTemplate.toString();
    }
}