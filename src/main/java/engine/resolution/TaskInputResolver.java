package engine.resolution;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import engine.compilation.CompiledTaskInput;
import engine.compilation.OutputReference;
import engine.compilation.value.CompiledValue;
import engine.compilation.value.LiteralValue;
import engine.compilation.value.ObjectValue;
import engine.compilation.value.ListValue;
import engine.compilation.value.OutputReferenceValue;
import engine.compilation.value.TemplateValue;
import engine.compilation.value.TemplatePart;
import engine.compilation.value.StringTemplatePart;
import engine.compilation.value.OutputReferenceTemplatePart;
import engine.execution.TaskExecutionResult;
import engine.execution.TaskStatus;
import engine.state.WorkflowState;

public class TaskInputResolver {

    public Map<String, Object> resolve(CompiledTaskInput taskInput, WorkflowState workflowState) {
        if (taskInput == null) {
            throw new IllegalArgumentException("Task input cannot be null");
        }

        if (workflowState == null) {
            throw new IllegalArgumentException("Workflow state cannot be null");
        }

        Object rawResolvedValue = resolveValue(taskInput.getInputRoot(), workflowState);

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

    private Object resolveValue(CompiledValue value, WorkflowState workflowState) {
        if (value instanceof LiteralValue) {
            LiteralValue literalValue = (LiteralValue) value;
            return literalValue.getValue();
        } else if (value instanceof OutputReferenceValue) {
            OutputReferenceValue outputReferenceValue = (OutputReferenceValue) value;
            OutputReference outputReference = outputReferenceValue.getOutputReference();

            String referencedTaskId = outputReference.getTaskId();

            TaskExecutionResult taskExecutionResult = workflowState.getTaskExecutionResult(referencedTaskId);

            if (taskExecutionResult.getStatus() != TaskStatus.SUCCEEDED) {
                throw new IllegalStateException("Referenced task did not succeed: " + referencedTaskId);
            }

            Map<String, Object> outputMap = taskExecutionResult.getOutput();

            String outputName = outputReference.getOutputName();

            if (!(outputMap.containsKey(outputName))) {
                throw new IllegalStateException("Task '" + referencedTaskId + "' does not contain a field named '" + outputName + "'");
            }

            return outputMap.get(outputReference.getOutputName());
        } else if (value instanceof TemplateValue) {
            return resolveTemplate((TemplateValue) value, workflowState);
        } else if (value instanceof ObjectValue) {
            return resolveObject((ObjectValue) value, workflowState);
        } else if (value instanceof ListValue) {
            return resolveList((ListValue) value, workflowState);
        } else {
            throw new IllegalArgumentException("Compiled value was not a valid compiled value type");
        }
    }

    private Map<String, Object> resolveObject(ObjectValue objectValue, WorkflowState workflowState) {
        Map<String, Object> resolvedMap = new LinkedHashMap<>();

        for (Map.Entry<String, CompiledValue> entry : objectValue.getFields().entrySet()) {
            resolvedMap.put(entry.getKey(), resolveValue(entry.getValue(), workflowState));
        }

        return Collections.unmodifiableMap(new LinkedHashMap<>(resolvedMap));
    }

    private List<Object> resolveList(ListValue listValue, WorkflowState workflowState) {
        List<CompiledValue> listValues = listValue.getValues();

        List<Object> resolvedList = new ArrayList<>(listValues.size());

        for (CompiledValue element : listValues) {
            resolvedList.add(resolveValue(element, workflowState));
        }

        return List.copyOf(resolvedList);
    }

    private String resolveTemplate(TemplateValue template, WorkflowState workflowState) {
        StringBuilder resolvedTemplate = new StringBuilder();

        for (TemplatePart templatePart : template.getTemplateParts()) {
            if (templatePart instanceof StringTemplatePart) {
                StringTemplatePart stringTemplatePart = (StringTemplatePart) templatePart;
                resolvedTemplate.append(stringTemplatePart.getText());
            } else if (templatePart instanceof OutputReferenceTemplatePart) {
                OutputReferenceTemplatePart outputReferenceTemplatePart = (OutputReferenceTemplatePart) templatePart;
                OutputReference outputReference = outputReferenceTemplatePart.getOutputReference();

                String referencedTaskId = outputReference.getTaskId();

                TaskExecutionResult taskExecutionResult = workflowState.getTaskExecutionResult(referencedTaskId);

                if (taskExecutionResult.getStatus() != TaskStatus.SUCCEEDED) {
                    throw new IllegalStateException("Referenced task did not succeed: " + referencedTaskId);
                }

                Map<String, Object> outputMap = taskExecutionResult.getOutput();

                if (!outputMap.containsKey(outputReference.getOutputName())) {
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