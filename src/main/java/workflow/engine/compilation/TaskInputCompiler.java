package workflow.engine.compilation;

import workflow.engine.workflow.TaskDefinition;

public interface TaskInputCompiler {
    CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context);
}