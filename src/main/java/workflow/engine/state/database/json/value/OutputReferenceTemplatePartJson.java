package workflow.engine.state.database.json.value;

import workflow.engine.state.database.json.OutputReferenceJson;

public class OutputReferenceTemplatePartJson implements TemplatePartJson {
    public OutputReferenceJson outputReferenceJson;

    public OutputReferenceTemplatePartJson(OutputReferenceJson outputReferenceJson) {
        this.outputReferenceJson = outputReferenceJson;
    }

    public OutputReferenceTemplatePartJson() {}
}