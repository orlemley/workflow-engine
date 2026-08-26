package workflow.engine.state.database.json;

import workflow.engine.state.database.json.value.CompiledValueJson;
import workflow.engine.task.ConditionOperator;

public class CompiledTaskConditionJson {
    public CompiledValueJson leftValue;
    public ConditionOperator conditionOperator;
    public CompiledValueJson rightValue;

    public CompiledTaskConditionJson(CompiledValueJson leftValue, ConditionOperator conditionOperator, CompiledValueJson rightValue) {
        this.leftValue = leftValue;
        this.conditionOperator = conditionOperator;
        this.rightValue = rightValue;
    }

    public CompiledTaskConditionJson() {}
}