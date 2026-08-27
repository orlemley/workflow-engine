package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.engine.compilation.value.*;
import workflow.web.dto.tasktype.SchemaDto;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class SchemaMapper {
    public SchemaDto convertToDto(ValueSchema schema) {
        if (schema == null) {
            throw new IllegalArgumentException("Schema cannot be null");
        }

        if (schema instanceof StringSchema stringSchema) {
            return new SchemaDto(
                    "string",
                    stringSchema.isNullable(),
                    stringSchema.isRestricted(),
                    stringSchema.getAllowedValues(),
                    null,
                    null,
                    false,
                    null
            );
        } else if (schema instanceof IntegerSchema integerSchema) {
            return new SchemaDto(
                    "integer",
                    integerSchema.isNullable(),
                    integerSchema.isRestricted(),
                    integerSchema.getAllowedValues(),
                    null,
                    null,
                    false,
                    null
            );
        } else if (schema instanceof NumberSchema numberSchema) {
            return new SchemaDto(
                    "number",
                    numberSchema.isNullable(),
                    numberSchema.isRestricted(),
                    numberSchema.getAllowedValues(),
                    null,
                    null,
                    false,
                    null
            );
        } else if (schema instanceof BooleanSchema booleanSchema) {
            return new SchemaDto(
                    "boolean",
                    booleanSchema.isNullable(),
                    false,
                    null,
                    null,
                    null,
                    false,
                    null
            );
        } else if (schema instanceof AnySchema anySchema) {
            return new SchemaDto(
                    "any",
                    anySchema.isNullable(),
                    anySchema.isRestricted(),
                    anySchema.getAllowedValues(),
                    null,
                    null,
                    false,
                    null
            );
        } else if (schema instanceof ListSchema listSchema) {
            ValueSchema elementSchema = listSchema.getElementSchema();

            SchemaDto elementSchemaDto = elementSchema == null ? null : convertToDto(elementSchema);

            return new SchemaDto(
                    "list",
                    listSchema.isNullable(),
                    false,
                    null,
                    null,
                    elementSchemaDto,
                    false,
                    null
            );
        } else if (schema instanceof ObjectSchema objectSchema) {
            Map<String, SchemaDto> fieldDtos = new LinkedHashMap<>();

            for (Map.Entry<String, ValueSchema> entry : objectSchema.getSchemaMap().entrySet()) {
                SchemaDto fieldDto = convertToDto(entry.getValue());

                fieldDtos.put(entry.getKey(), fieldDto);
            }

            ValueSchema unknownValuesSchema = objectSchema.getUnknownValuesSchema();

            SchemaDto unknownValuesSchemaDto = unknownValuesSchema == null ? null : convertToDto(unknownValuesSchema);

            return new SchemaDto(
                    "object",
                    objectSchema.isNullable(),
                    false,
                    null,
                    fieldDtos,
                    null,
                    objectSchema.allowsUnknownValues(),
                    unknownValuesSchemaDto
            );
        } else {
            throw new IllegalArgumentException(
                    "Unrecognized value schema type: " + schema.getClass().getName()
            );
        }
    }
}