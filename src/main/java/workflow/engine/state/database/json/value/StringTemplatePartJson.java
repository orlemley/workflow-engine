package workflow.engine.state.database.json.value;

public class StringTemplatePartJson implements TemplatePartJson {
    public String text;

    public StringTemplatePartJson(String text) {
        this.text = text;
    }

    public StringTemplatePartJson() {}
}