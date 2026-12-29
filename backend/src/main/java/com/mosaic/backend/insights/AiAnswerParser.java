package com.mosaic.backend.insights;

import com.mosaic.backend.imports.AiJson;
import com.mosaic.backend.insights.AiDtos.ChatResponse;
import com.mosaic.backend.insights.AiDtos.Insight;
import com.mosaic.backend.insights.AiDtos.InsightsResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads the AI's JSON answer and keeps only safe, short, expected pieces. Throws IllegalArgumentException if unusable. */
final class AiAnswerParser {

    private static final Set<String> TYPES = Set.of("good", "warning", "info");
    private static final Set<String> LEVELS = Set.of("high", "medium", "low");

    private AiAnswerParser() {
    }

    static InsightsResponse insights(String raw, String generatedAt) {
        Map<?, ?> root = root(raw);
        String headline = text(root.get("headline"), 220);
        List<Insight> insights = new ArrayList<>();
        if (root.get("insights") instanceof List<?> list) {
            for (Object o : list) {
                if (insights.size() >= 6) {
                    break;
                }
                if (o instanceof Map<?, ?> m) {
                    String title = text(m.get("title"), 80);
                    String detail = text(m.get("detail"), 320);
                    String type = text(m.get("type"), 10).toLowerCase();
                    if (!title.isEmpty()) {
                        insights.add(new Insight(TYPES.contains(type) ? type : "info", title, detail));
                    }
                }
            }
        }
        if (headline.isEmpty() && insights.isEmpty()) {
            throw new IllegalArgumentException("empty answer");
        }
        return new InsightsResponse(generatedAt, false, headline, insights,
                strings(root.get("actions"), 5, 220), strings(root.get("doubts"), 5, 260));
    }

    static ChatResponse chat(String raw) {
        Map<?, ?> root = root(raw);
        String answer = text(root.get("answer"), 1200);
        if (answer.isEmpty()) {
            throw new IllegalArgumentException("empty answer");
        }
        String conf = text(root.get("confidence"), 10).toLowerCase();
        String ask = text(root.get("askBack"), 250);
        if (ask.equalsIgnoreCase("null")) {
            ask = "";
        }
        return new ChatResponse(answer, LEVELS.contains(conf) ? conf : "low",
                strings(root.get("doubts"), 5, 260), ask.isEmpty() ? null : ask);
    }

    private static Map<?, ?> root(String raw) {
        Object o = AiJson.parse(raw);
        if (o instanceof Map<?, ?> m) {
            return m;
        }
        throw new IllegalArgumentException("not an object");
    }

    static String text(Object o, int max) {
        if (!(o instanceof String s)) {
            return "";
        }
        String t = s.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        return t.length() > max ? t.substring(0, max - 1).trim() + "…" : t;
    }

    static List<String> strings(Object o, int maxItems, int maxLen) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object x : list) {
                String t = text(x, maxLen);
                if (!t.isEmpty() && out.size() < maxItems) {
                    out.add(t);
                }
            }
        }
        return out;
    }
}