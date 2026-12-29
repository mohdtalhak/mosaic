package com.mosaic.backend.export;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Builds a CSV that opens correctly in Excel (UTF-8 with BOM, CRLF lines).
 * Cells that could run as a formula in Excel (start with = + - @) get a leading apostrophe.
 */
public final class CsvWriter {

    private final StringBuilder sb = new StringBuilder("\uFEFF");

    public CsvWriter row(List<?> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(cell(cells.get(i)));
        }
        sb.append("\r\n");
        return this;
    }

    public byte[] bytes() {
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    static String cell(Object o) {
        if (o == null) {
            return "";
        }
        String s = guard(o.toString());
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    static String guard(String s) {
        if (s.isEmpty()) {
            return s;
        }
        char c = s.charAt(0);
        boolean risky = c == '=' || c == '@' || c == '\t' || c == '\r';
        if ((c == '+' || c == '-') && s.length() > 1) {
            char n = s.charAt(1);
            risky = !(Character.isDigit(n) || n == '.' || n == ' ');
        }
        return risky ? "'" + s : s;
    }
}