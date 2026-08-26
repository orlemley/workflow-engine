package workflow.engine.state.database.json.value;

import java.util.List;

public class ListValueJson implements CompiledValueJson {
    public List<CompiledValueJson> values;

    public ListValueJson(List<CompiledValueJson> values) {
        this.values = values;
    }

    public ListValueJson() {}
}