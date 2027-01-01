package com.shumai.taczpip.client;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Render thread only. Cache field descriptors, never a view's values or GL resources. */
final class DhFieldCache {
    private static final Map<Class<?>, Field[]> instances = new HashMap<>();
    private static final Map<Class<?>, Map<String, Field>> named = new HashMap<>();
    private DhFieldCache() {}

    static Field[] instanceFields(Class<?> type) {
        return instances.computeIfAbsent(type, key -> {
            Field[] fields = Arrays.stream(key.getDeclaredFields())
                    .filter(f -> !Modifier.isStatic(f.getModifiers())).toArray(Field[]::new);
            for (Field f : fields) f.setAccessible(true);
            return fields;
        });
    }

    static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Map<String, Field> fields = named.computeIfAbsent(type, key -> new HashMap<>());
        Field result = fields.get(name);
        if (result == null) {
            result = type.getDeclaredField(name);
            result.setAccessible(true);
            fields.put(name, result);
        }
        return result;
    }
}
