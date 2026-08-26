package workflow.engine.state.database.json.value;

public class LiteralValueJson implements CompiledValueJson {
    public Object value;

    public LiteralValueJson(Object value) {
        this.value = value;
    }

    public LiteralValueJson() {}
}