package engine.interpolation;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import engine.task.TaskContext;

public class TaskOutputConverter {
    private static final Pattern OUTPUT_PATTERN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_-]+)\\.output\\s*}}");

    public Map<String, Object> convertConfig(Map<String, Object> config, TaskContext context) {
        if (config == null) {
            return Map.of();
        }

        Map<String, Object> convertedConfig = new HashMap<>();

        for (Map.Entry<String, Object> entry : config.entrySet()) {
            Object value = entry.getValue();

            if (value instanceof String) {
                convertedConfig.put(entry.getKey(), convertText((String) value, context));
            } else {
                convertedConfig.put(entry.getKey(), value);
            }
        }

        return convertedConfig;
    }

    private String convertText(String text, TaskContext context) {
        Matcher matcher = OUTPUT_PATTERN.matcher(text);
        StringBuffer convertedText = new StringBuffer();

        while (matcher.find()) {
            String taskId = matcher.group(1);

            if (!context.containsTaskId(taskId)) {
                throw new IllegalArgumentException("No output available for referenced task: " + taskId);
            }

            Object taskOutput = context.getOutput(taskId);

            if (taskOutput == null) {
                throw new IllegalArgumentException("Referenced task output cannot be null: " + taskId);
            }

            matcher.appendReplacement(convertedText, Matcher.quoteReplacement(taskOutput.toString()));
        }

        matcher.appendTail(convertedText);

        return convertedText.toString();
    }
}