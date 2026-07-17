package engine.task.tasks;

import engine.task.OldTaskRegistry;

public class DefaultTasks {
    public static OldTaskRegistry buildDefaultRegistry() {
        OldTaskRegistry registry = new OldTaskRegistry();
        registerDefaultInto(registry);
        return registry;
    }

    public static void registerDefaultInto(OldTaskRegistry registry) {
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

