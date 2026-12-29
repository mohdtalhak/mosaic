package com.mosaic.backend.insights;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Turns any small result object (a record or a class with getters) into a map that keeps ONLY numbers
 * and true/false values. Names, text and lists are dropped, so nothing personal can reach the AI by accident.
 */
final class PlainData {

    private PlainData() {
    }

    static Map<String, Object> numbersOnly(Object o) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (o == null) {
            return out;
        }
        Class<?> c = o.getClass();
        try {
            if (c.isRecord()) {
                for (RecordComponent rc : c.getRecordComponents()) {
                    Method m = rc.getAccessor();
                    m.setAccessible(true);
                    keep(out, rc.getName(), m.invoke(o));
                }
            } else {
                for (Method m : c.getMethods()) {
                    String n = m.getName();
                    if (m.getParameterCount() == 0 && n.startsWith("get") && n.length() > 3 && !n.equals("getClass")) {
                        m.setAccessible(true);
                        keep(out, Character.toLowerCase(n.charAt(3)) + n.substring(4), m.invoke(o));
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return new LinkedHashMap<>();
        }
        return out;
    }

    private static void keep(Map<String, Object> out, String key, Object v) {
        if (v instanceof BigDecimal bd) {
            out.put(key, bd.scale() <= 0 ? (Object) bd.longValue() : (Object) bd.doubleValue());
        } else if (v instanceof Number || v instanceof Boolean) {
            out.put(key, v);
        }
    }
}