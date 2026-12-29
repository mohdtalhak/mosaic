package com.mosaic.backend.imports;

/** Public doorway to the small JSON reader/writer, so other packages (insights) can use it. */
public final class AiJson {

    private AiJson() {
    }

    public static Object parse(String text) {
        return MiniJson.parse(text);
    }

    public static String write(Object value) {
        return MiniJson.write(value);
    }
}