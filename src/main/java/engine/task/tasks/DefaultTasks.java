package engine.task.tasks;

import engine.task.TaskRegistry;

public class DefaultTasks {
    public static TaskRegistry buildDefaultRegistry() {
        TaskRegistry registry = new TaskRegistry();
        registerDefaultInto(registry);
        return registry;
    }

    public static void registerDefaultInto(TaskRegistry registry) {
        registry.register("print.message", new PrintMessageTaskFactory());
        registry.register("succeed", new SucceedTaskFactory());
        registry.register("fail", new FailTaskFactory());
        registry.register("fail-then-succeed", new FailThenSucceedTaskFactory());
        registry.register("file.write", new WriteFileTaskFactory());
        registry.register("file.read", new ReadFileTaskFactory());
        registry.register("text.upper", new UppercaseTextTaskFactory());
        registry.register("text.lower", new LowercaseTextTaskFactory());
        registry.register("text.replace", new ReplaceTextTaskFactory());
    }
}

