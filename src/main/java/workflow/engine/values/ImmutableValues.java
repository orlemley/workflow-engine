package workflow.engine.values;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.math.BigDecimal;
import java.math.BigInteger;

public final class ImmutableValues {
    private ImmutableValues() {}

    public static Map<String, Object> deepImmutableCopyMap(Map<String, ?> map) {
        if (map == null) {
            throw new IllegalArgumentException("Map cannot be null");
        }

        Map<String, Object> copyMap = new LinkedHashMap<>();

        for (Map.Entry<String, ?> entry : map.entrySet()) {
            String key = entry.getKey();

            if (key == null) {
                throw new IllegalArgumentException("Map key cannot be null");
            }

            copyMap.put(key, deepImmutableCopy(entry.getValue()));
        }

        return Collections.unmodifiableMap(copyMap);
    }

    public static List<Object> deepImmutableCopyList(List<?> list) {
        if (list == null) {
            throw new IllegalArgumentException("List cannot be null");
        }

        List<Object> copyList = new ArrayList<>(list.size());

        for (Object value : list) {
            copyList.add(deepImmutableCopy(value));
        }

        return Collections.unmodifiableList(copyList);
    }

    public static Object deepImmutableCopy(Object value) {
        if (value == null
                || value instanceof String
                || value instanceof Boolean
                || value instanceof Integer
                || value instanceof Long
                || value instanceof Short
                || value instanceof Byte
                || value instanceof BigInteger
                || value instanceof BigDecimal) {
            return value;
        }

        if (value instanceof Float) {
            Float floatValue = (Float) value;

            if (!Float.isFinite(floatValue)) {
                throw unsupportedValue(value);
            }

            return floatValue;
        }

        if (value instanceof Double) {
            Double doubleValue = (Double) value;

            if (!Double.isFinite(doubleValue)) {
                throw unsupportedValue(value);
            }

            return doubleValue;
        }

        if (value instanceof Map<?, ?>) {
            Map<?, ?> mapValue = (Map<?, ?>) value;

            return copyUnknownMap(mapValue);
        }

        if (value instanceof List<?>) {
            List<?> listValue = (List<?>) value;

            return deepImmutableCopyList(listValue);
        }

        throw unsupportedValue(value);
    }

    private static Map<String, Object> copyUnknownMap(Map<?, ?> map) {
        Map<String, Object> copyMap = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String)) {
                throw new IllegalArgumentException("Immutable map keys must be strings but a map has a non-string key: " + entry.getKey());
            }

            copyMap.put((String) entry.getKey(), deepImmutableCopy(entry.getValue()));
        }

        return Collections.unmodifiableMap(copyMap);
    }

    private static IllegalArgumentException unsupportedValue(Object value) {
        return new IllegalArgumentException("Unsupported immutable value type: " + value.getClass().getName());
    }
}