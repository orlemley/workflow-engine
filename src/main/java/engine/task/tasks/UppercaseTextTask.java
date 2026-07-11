package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class UppercaseTextTask implements WorkflowTask {
    private final String text;

    public UppercaseTextTask(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }

        this.text = text;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        if (text.isBlank()) {
            return TaskResult.success(text, "Text was blank");
        }

        String uppercaseText = text.toUpperCase();

        return TaskResult.success(uppercaseText, "Converted text to uppercase");
    }
}