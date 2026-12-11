package com.mosaic.backend.common;

public final class SearchUtil {

    private SearchUtil() {}

    public static String normalize(String q) {
        return (q == null || q.isBlank()) ? null : q.trim().toLowerCase();
    }

    public static boolean matches(String needle, String... fields) {
        for (String f : fields) {
            if (f != null && f.toLowerCase().contains(needle)) {
                return true;
            }
        }
        return false;
    }
}