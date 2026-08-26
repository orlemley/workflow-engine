package workflow.engine.state.database.json.value;

import java.util.List;

public class TemplateValueJson implements CompiledValueJson {
    public List<TemplatePartJson> templatePartJsons;

    public TemplateValueJson(List<TemplatePartJson> templatePartJsons) {
        this.templatePartJsons = templatePartJsons;
    }

    public TemplateValueJson() {}
}