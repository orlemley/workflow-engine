package engine.compilation;

import engine.workflow.TaskDefinition;

public interface TaskInputCompiler {
    CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context);
}