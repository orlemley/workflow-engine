package workflow.engine.state.database.json.value;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "type"
)

@JsonSubTypes(
    {
        @JsonSubTypes.Type(
                value = LiteralValueJson.class,
                name = "literal"
        ),
        @JsonSubTypes.Type(
                value = ObjectValueJson.class,
                name = "object"
        ),
        @JsonSubTypes.Type(
                value = ListValueJson.class,
                name = "list"
        ),
        @JsonSubTypes.Type(
                value = OutputReferenceValueJson.class,
                name = "output_reference"
        ),
        @JsonSubTypes.Type(
                value = TemplateValueJson.class,
                name = "template"
        )
    }
)

public interface CompiledValueJson {}