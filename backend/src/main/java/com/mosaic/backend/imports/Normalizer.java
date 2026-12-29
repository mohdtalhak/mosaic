package com.mosaic.backend.imports;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;

/** Cleans single values. Every method returns null when the value is not usable. */
final class Normalizer {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@<>,;]+@[^\\s@<>,;]+\\.[^\\s@<>,;]{2,}$");

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            fmt("uuuu-M-d"), fmt("d/M/uuuu"), fmt("d-M-uuuu"), fmt("d.M.uuuu"));

    private Normalizer() {}

    private static DateTimeFormatter fmt(String p) {
        return DateTimeFormatter.ofPattern(p).withResolverStyle(ResolverStyle.STRICT);
    }

    /** Indian mobile style: 10 digits. +91 / 91 / leading 0 are removed. Other countries: +digits (8-15). */
    static String phone(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim().replaceAll("\\.0+$", "");      // Excel sometimes gives 9876543210.0
        if (t.isEmpty()) {
            return null;
        }
        boolean plus = t.startsWith("+");
        String d = t.replaceAll("[^0-9]", "");
        if (d.length() == 12 && d.startsWith("91")) {
            return d.substring(2);
        }
        if (d.length() == 11 && d.startsWith("0")) {
            return d.substring(1);
        }
        if (d.length() == 10) {
            return d;
        }
        if (plus && d.length() >= 8 && d.length() <= 15) {
            return "+" + d;
        }
        return null;
    }

    static String email(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim().toLowerCase();
        return (t.length() <= 254 && EMAIL.matcher(t).matches()) ? t : null;
    }

    /** yyyy-MM-dd, or Indian day/month/year with / - or . */
    static LocalDate date(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                return LocalDate.parse(t, f);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return null;
    }

    /** Whole numbers come back as Long, others as Double. Accepts 1,50,000 and a rupee sign. */
    static Number number(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number n) {
            return n;
        }
        String t = raw.toString().trim().replace(",", "").replace("₹", "").replace("Rs.", "")
                .replace("Rs", "").trim();
        if (t.isEmpty()) {
            return null;
        }
        try {
            double d = Double.parseDouble(t);
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return null;
            }
            return (d == Math.rint(d) && Math.abs(d) < 1e15) ? (Number) (long) d : (Number) d;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
