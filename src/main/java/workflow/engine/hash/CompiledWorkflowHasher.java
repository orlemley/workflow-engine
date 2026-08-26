package workflow.engine.hash;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledTaskCondition;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.compilation.OutputReference;
import workflow.engine.compilation.value.*;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.policy.RetryStrategy;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.Dependency;

public class CompiledWorkflowHasher {
    public String hash(CompiledWorkflow compiledWorkflow) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new RuntimeException("SHA-256 threw No Such Algorithm Exception", exception);
        }

        HashWriter writer = new HashWriter(digest);
        writer.putInt(HashFormat.VERSION);

        hashCompiledTasks(compiledWorkflow.getCompiledTasks(), writer);

        hashDependencies(compiledWorkflow.getDependencies(), writer);

        byte[] hashBytes = digest.digest();

        return HexFormat.of().formatHex(hashBytes);
    }

    public void hashCompiledTasks(Map<String, CompiledTask> compiledTasks, HashWriter writer) {
        List<CompiledTask> compiledTasksList = new ArrayList<>(compiledTasks.values());
        compiledTasksList.sort(Comparator.comparing(CompiledTask::getTaskId));

        writer.putInt(compiledTasksList.size());

        for (CompiledTask compiledTask : compiledTasksList) {
            hashTask(compiledTask, writer);
        }
    }

    public void hashDependencies(Set<Dependency> dependencies, HashWriter writer) {
        List<Dependency> dependenciesList = new ArrayList<>(dependencies);

        dependenciesList.sort(Comparator.comparing(Dependency::getPrerequisiteTaskId).thenComparing(Dependency::getDependentTaskId));

        writer.putInt(dependenciesList.size());

        for (Dependency dependency : dependenciesList) {
            writer.putString(dependency.getPrerequisiteTaskId());
            writer.putString(dependency.getDependentTaskId());
        }
    }

    public void hashTask(CompiledTask compiledTask, HashWriter writer) {
        writer.putString(compiledTask.getTaskId());

        TaskType taskType = compiledTask.getType();

        writer.putString(taskType.getName());
        writer.putInt(taskType.getVersion());

        hashCompiledValue(compiledTask.getCompiledTaskInput().getInputRoot(), writer);

        RetryPolicy retryPolicy = compiledTask.getRetryPolicy();

        writer.putInt(retryPolicy.getMaxAttempts());
        writer.putLong(retryPolicy.getInitialDelayMs());

        RetryStrategy retryStrategy = retryPolicy.getStrategy();

        switch(retryStrategy) {
            case NONE:
                writer.putByte(HashFormat.RETRY_NONE);
                break;
            case FIXED_DELAY:
                writer.putByte((HashFormat.RETRY_FIXED_DELAY));
                break;
            case EXPONENTIAL_BACKOFF:
                writer.putByte(HashFormat.RETRY_EXPONENTIAL_BACKOFF);
                break;
            default:
                throw new IllegalStateException("Unrecognized retry strategy: " + retryStrategy);
        }

        hashCondition(compiledTask.getCompiledTaskCondition(), writer);

        writer.putByte(HashFormat.BOOLEAN_LITERAL);
        writer.putByte((byte) ((compiledTask.allowsSkippedPredecessors()) ? 1 : 0));
    }

    private void hashCompiledValue(CompiledValue compiledValue, HashWriter writer) {
        if (compiledValue instanceof LiteralValue) {
            writer.putByte(HashFormat.LITERAL_VALUE);

            LiteralValue literalValue = (LiteralValue) compiledValue;

            Object value = literalValue.getValue();

            if (value == null) {
                writer.putByte(HashFormat.NULL_LITERAL);
            } else if (value instanceof Boolean) {
                writer.putByte(HashFormat.BOOLEAN_LITERAL);
                writer.putByte((byte) (((Boolean) value) ? 1 : 0));
            } else if (value instanceof Integer) {
                writer.putByte(HashFormat.INT_LITERAL);
                writer.putInt((Integer) value);
            } else if (value instanceof Number) {
                writer.putByte(HashFormat.NUMBER_LITERAL);
                writer.putLong(Double.doubleToRawLongBits(((Number) value).doubleValue()));
            } else if (value instanceof String) {
                writer.putByte(HashFormat.STRING_LITERAL);
                writer.putString((String) value);
            } else {
                throw new IllegalStateException("Unrecognized literal value type: " + value.getClass());
            }
        } else if (compiledValue instanceof OutputReferenceValue) {
            writer.putByte(HashFormat.OUTPUT_REFERENCE_VALUE);

            OutputReferenceValue outputReferenceValue = (OutputReferenceValue) compiledValue;

            OutputReference outputReference = outputReferenceValue.getOutputReference();

            writer.putString(outputReference.getTaskId());
            writer.putString(outputReference.getOutputName());
        } else if (compiledValue instanceof TemplateValue) {
            writer.putByte(HashFormat.TEMPLATE_VALUE);

            TemplateValue templateValue = (TemplateValue) compiledValue;

            List<TemplatePart> templateParts = templateValue.getTemplateParts();

            writer.putInt(templateParts.size());

            for (TemplatePart templatePart : templateParts) {
                if (templatePart instanceof StringTemplatePart) {
                    writer.putByte(HashFormat.STRING_TEMPLATE_PART);

                    StringTemplatePart stringTemplatePart = (StringTemplatePart) templatePart;

                    writer.putString(stringTemplatePart.getText());
                } else if (templatePart instanceof OutputReferenceTemplatePart) {
                    writer.putByte(HashFormat.OUTPUT_REFERENCE_TEMPLATE_PART);

                    OutputReferenceTemplatePart outputReferenceTemplatePart = (OutputReferenceTemplatePart) templatePart;

                    OutputReference outputReference = outputReferenceTemplatePart.getOutputReference();

                    writer.putString(outputReference.getTaskId());
                    writer.putString(outputReference.getOutputName());
                }
            }
        } else if (compiledValue instanceof ObjectValue) {
            writer.putByte(HashFormat.OBJECT_VALUE);

            ObjectValue objectValue = (ObjectValue) compiledValue;

            Map<String, CompiledValue> fields = objectValue.getFields();

            List<String> fieldNames = new ArrayList<>(fields.keySet());

            Collections.sort(fieldNames);

            writer.putInt(fieldNames.size());

            for (String fieldName : fieldNames) {
                writer.putString(fieldName);
                hashCompiledValue(fields.get(fieldName), writer);
            }
        } else if (compiledValue instanceof ListValue) {
            writer.putByte(HashFormat.LIST_VALUE);

            ListValue listValue = (ListValue) compiledValue;

            List<CompiledValue> values = listValue.getValues();

            writer.putInt(values.size());

            for (CompiledValue value : values) {
                hashCompiledValue(value, writer);
            }
        } else {
            throw new IllegalStateException("Unrecognized compiled value type: " + compiledValue.getClass());
        }
    }

    private void hashCondition(CompiledTaskCondition compiledTaskCondition, HashWriter writer) {
        if (compiledTaskCondition == null) {
            writer.putByte(HashFormat.NO_CONDITION);

            return;
        }

        writer.putByte(HashFormat.CONDITION);

        hashCompiledValue(compiledTaskCondition.getLeftCompiledValue(), writer);

        writer.putString(compiledTaskCondition.getConditionOperator().name());

        hashCompiledValue(compiledTaskCondition.getRightCompiledValue(), writer);
    }
}