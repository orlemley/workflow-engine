package engine.state.database.json.value;

import engine.state.database.json.OutputReferenceJson;

public class OutputReferenceValueJson implements CompiledValueJson {
    public OutputReferenceJson outputReferenceJson;

    public OutputReferenceValueJson(OutputReferenceJson outputReferenceJson) {
        this.outputReferenceJson = outputReferenceJson;
    }

    public OutputReferenceValueJson() {}
}