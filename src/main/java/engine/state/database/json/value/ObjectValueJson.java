package engine.state.database.json.value;

import java.util.Map;
import java.util.Objects;

public class ObjectValueJson implements CompiledValueJson {
    public Map<String, CompiledValueJson> fields;

    public ObjectValueJson(Map<String, CompiledValueJson> fields) {
        this.fields = fields;
    }

    public ObjectValueJson() {}
}