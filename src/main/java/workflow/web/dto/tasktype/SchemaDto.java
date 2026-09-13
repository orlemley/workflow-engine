package workflow.web.dto.tasktype;

import java.util.*;

public class SchemaDto {
    public String type;
    public boolean nullable;
    public boolean restricted;
    public Set<?> allowedValues;
    public Map<String, SchemaDto> fields;
    public SchemaDto elementSchema;
    public boolean allowsUnknownValues;
    public SchemaDto unknownValuesSchema;

    public SchemaDto(String type, boolean nullable, boolean restricted, Set<?> allowedValues, Map<String, SchemaDto> fields, SchemaDto elementSchema, boolean allowsUnknownValues, SchemaDto unknownValuesSchema) {
        this.type = type;
        this.nullable = nullable;
        this.restricted = restricted;
        this.allowedValues = allowedValues == null ? null : Collections.unmodifiableSet(new LinkedHashSet<>(allowedValues));
        this.fields = fields == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
        this.elementSchema = elementSchema;
        this.allowsUnknownValues = allowsUnknownValues;
        this.unknownValuesSchema = unknownValuesSchema;
    }
}