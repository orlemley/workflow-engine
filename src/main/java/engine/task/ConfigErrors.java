package engine.task;

import java.util.Collection;

public final class ConfigErrors {
    private ConfigErrors() {}

    public static String unrecognizedValueMessage(String taskType, String fieldName, String unrecognizedValue, Collection<String> allowedValues) {
        return "Unrecognized value for " + taskType + " config field '" + fieldName + "': " + unrecognizedValue + "; Must be one of: '" + String.join("', '", allowedValues) + "'";
    }

    public static String wrongValueTypeMessage(String taskId, String type, String fieldName) {
        return "Task '" + taskId + "' requires a " + type + " config field named '" + fieldName + "'";
    }
}