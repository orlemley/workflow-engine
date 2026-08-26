package workflow.engine.state.database;

import workflow.engine.compilation.OutputReference;
import workflow.engine.compilation.value.*;
import workflow.engine.state.database.json.OutputReferenceJson;
import workflow.engine.state.database.json.value.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CompiledValueJsonConverter {
    public CompiledValueJson convertToJson(CompiledValue value) {
        if (value == null) {
            throw new IllegalArgumentException("Compiled value cannot be null");
        }

        if (value instanceof LiteralValue) {
            LiteralValue literalValue = (LiteralValue) value;

            return new LiteralValueJson(literalValue.getValue());
        } else if (value instanceof ObjectValue) {
            ObjectValue objectValue = (ObjectValue) value;

            Map<String, CompiledValueJson> fields = new LinkedHashMap<>();

            for (Map.Entry<String, CompiledValue> entry : objectValue.getFields().entrySet()) {
                CompiledValueJson convertedFieldValueJson = convertToJson(entry.getValue());

                fields.put(entry.getKey(), convertedFieldValueJson);
            }

            return new ObjectValueJson(fields);
        } else if (value instanceof ListValue) {
            ListValue listValue = (ListValue) value;

            List<CompiledValueJson> values = new ArrayList<>();

            for (CompiledValue elementValue : listValue.getValues()) {
                CompiledValueJson convertedElementValueJson = convertToJson(elementValue);

                values.add(convertedElementValueJson);
            }

            return new ListValueJson(values);
        } else if (value instanceof OutputReferenceValue) {
            OutputReferenceValue outputReferenceValue = (OutputReferenceValue) value;
            OutputReference outputReference = outputReferenceValue.getOutputReference();
            OutputReferenceJson outputReferenceJson = new OutputReferenceJson(outputReference.getTaskId(), outputReference.getOutputName());

            return new OutputReferenceValueJson(outputReferenceJson);
        } else if (value instanceof TemplateValue templateValue) {
            List<TemplatePartJson> templatePartJsons = new ArrayList<>();

            for (TemplatePart templatePart : templateValue.getTemplateParts()) {
                if (templatePart instanceof StringTemplatePart) {
                    StringTemplatePartJson stringTemplatePartJson = new StringTemplatePartJson(((StringTemplatePart) templatePart).getText());

                    templatePartJsons.add(stringTemplatePartJson);
                } else if (templatePart instanceof OutputReferenceTemplatePart) {
                    OutputReference outputReference = ((OutputReferenceTemplatePart) templatePart).getOutputReference();
                    OutputReferenceJson outputReferenceJson = new OutputReferenceJson(outputReference.getTaskId(), outputReference.getOutputName());
                    OutputReferenceTemplatePartJson outputReferenceTemplatePartJson = new OutputReferenceTemplatePartJson(outputReferenceJson);

                    templatePartJsons.add(outputReferenceTemplatePartJson);
                }
            }

            return new TemplateValueJson(templatePartJsons);
        } else {
            throw new IllegalStateException("Unrecognized compiled value type: " + value.getClass().getName());
        }
    }

    public CompiledValue convertFromJson(CompiledValueJson compiledValueJson) {
        if (compiledValueJson == null) {
            throw new IllegalArgumentException("Compiled value json cannot be null");
        }

        if (compiledValueJson instanceof LiteralValueJson) {
            LiteralValueJson literalValueJson = (LiteralValueJson) compiledValueJson;

            return new LiteralValue(literalValueJson.value);
        } else if (compiledValueJson instanceof ObjectValueJson) {
            ObjectValueJson objectValueJson = (ObjectValueJson) compiledValueJson;

            Map<String, CompiledValue> fields = new LinkedHashMap<>();

            for (Map.Entry<String, CompiledValueJson> entry : objectValueJson.fields.entrySet()) {
                CompiledValue fieldCompiledValue = convertFromJson(entry.getValue());

                fields.put(entry.getKey(), fieldCompiledValue);
            }

            return new ObjectValue(fields);
        } else if (compiledValueJson instanceof ListValueJson) {
            ListValueJson listValueJson = (ListValueJson) compiledValueJson;

            List<CompiledValue> values = new ArrayList<>();

            for (CompiledValueJson elementCompiledValueJson : listValueJson.values) {
                CompiledValue elementCompiledValue = convertFromJson(elementCompiledValueJson);

                values.add(elementCompiledValue);
            }

            return new ListValue(values);
        } else if (compiledValueJson instanceof OutputReferenceValueJson) {
            OutputReferenceValueJson outputReferenceValueJson = (OutputReferenceValueJson) compiledValueJson;
            OutputReferenceJson outputReferenceJson = outputReferenceValueJson.outputReferenceJson;
            OutputReference outputReference = new OutputReference(outputReferenceJson.taskId, outputReferenceJson.outputName);

            return new OutputReferenceValue(outputReference);

        } else if (compiledValueJson instanceof TemplateValueJson) {
            TemplateValueJson templateValueJson = (TemplateValueJson) compiledValueJson;

            List<TemplatePart> templateParts = new ArrayList<>();

            for (TemplatePartJson templatePartJson : templateValueJson.templatePartJsons) {
                if (templatePartJson instanceof StringTemplatePartJson) {
                    StringTemplatePartJson stringTemplatePartJson = (StringTemplatePartJson) templatePartJson;
                    StringTemplatePart stringTemplatePart = new StringTemplatePart(stringTemplatePartJson.text);

                    templateParts.add(stringTemplatePart);
                } else if (templatePartJson instanceof OutputReferenceTemplatePartJson) {
                    OutputReferenceTemplatePartJson outputReferenceTemplatePartJson = (OutputReferenceTemplatePartJson) templatePartJson;
                    OutputReferenceJson outputReferenceJson = outputReferenceTemplatePartJson.outputReferenceJson;
                    OutputReference outputReference = new OutputReference(outputReferenceJson.taskId, outputReferenceJson.outputName);
                    OutputReferenceTemplatePart outputReferenceTemplatePart = new OutputReferenceTemplatePart(outputReference);

                    templateParts.add(outputReferenceTemplatePart);
                }
            }

            return new TemplateValue(templateParts);
        } else {
            throw new IllegalStateException("Unsupported compiled value json type: " + compiledValueJson.getClass().getName());
        }
    }
}