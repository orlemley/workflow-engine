package workflow.engine.state.database.json.value;

import java.util.Map;

public class ObjectValueJson implements CompiledValueJson {
    public Map<String, CompiledValueJson> fields;

    public ObjectValueJson(Map<String, CompiledValueJson> fields) {
        this.fields = fields;
    }

    public ObjectValueJson() {}
}