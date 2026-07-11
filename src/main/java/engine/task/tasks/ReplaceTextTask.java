package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class ReplaceTextTask implements WorkflowTask {
    private final String text;
    private final String target;
    private final String replacement;

    public ReplaceTextTask(String text, String target, String replacement) {
        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }

        if (target == null || target.isEmpty()) {
            throw new IllegalArgumentException("Target cannot be null or empty");
        }

        if (replacement == null) {
            throw new IllegalArgumentException("Replacement cannot be null");
        }

        this.text = text;
        this.target = target;
        this.replacement = replacement;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        if (text.isEmpty()) {
            return TaskResult.success(text, "Text was empty");
        }

        String replacedText = text.replace(target, replacement);

        return TaskResult.success(replacedText, "Replaced " + target + " with " + replacement);
    }
}