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
                value = StringTemplatePartJson.class,
                name = "string"
        ),
        @JsonSubTypes.Type(
                value = OutputReferenceTemplatePartJson.class,
                name = "output_reference"
        )
    }
)

public interface TemplatePartJson {}