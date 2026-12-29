package com.mosaic.backend.insights;

import java.util.List;

/** Request and response shapes of the AI endpoints. */
public final class AiDtos {

    private AiDtos() {
    }

    /** type is "good", "warning" or "info". */
    public record Insight(String type, String title, String detail) {
    }

    public record InsightsResponse(String generatedAt, boolean cached, String headline,
                                   List<Insight> insights, List<String> actions, List<String> doubts) {
        public InsightsResponse withCached(boolean value) {
            return new InsightsResponse(generatedAt, value, headline, insights, actions, doubts);
        }
    }

    /** role is "user" or "assistant". */
    public record ChatTurn(String role, String text) {
    }

    public record ChatRequest(String question, List<ChatTurn> history) {
    }

    /** confidence is "high", "medium" or "low". askBack is a question the AI wants to ask the user, or null. */
    public record ChatResponse(String answer, String confidence, List<String> doubts, String askBack) {
    }
}