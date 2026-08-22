package engine.state.database.json;

import engine.state.database.json.value.CompiledValueJson;

public class CompiledTaskInputJson {
    public CompiledValueJson inputRootJson;

    public CompiledTaskInputJson(CompiledValueJson inputRootJson) {
        this.inputRootJson = inputRootJson;
    }

    public CompiledTaskInputJson() {}
}