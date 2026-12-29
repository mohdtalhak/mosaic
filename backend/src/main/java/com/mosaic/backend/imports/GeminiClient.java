package com.mosaic.backend.imports;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GeminiClient implements AiClient {

    private final RestClient http;
    private final boolean enabled;
    private final String apiKey;
    private final String model;

    public GeminiClient(@Value("${mosaic.ai.enabled:false}") boolean enabled,
                        @Value("${mosaic.ai.api-key:}") String apiKey,
                        @Value("${mosaic.ai.model:}") String model) {
        this.enabled = enabled;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.http = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com/v1beta")
                .requestFactory(factory)
                .build();
    }

    @Override
    public boolean isEnabled() {
        return enabled && !apiKey.isBlank() && !model.isBlank();
    }

    @Override
    public String generateJson(String systemInstruction, String userMessage) {
        Map<String, Object> body = Map.of(
                "system_instruction", Map.of("parts", List.of(Map.of("text", systemInstruction))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userMessage)))),
                "generationConfig", Map.of("temperature", 0, "responseMimeType", "application/json"));
        try {
            Map<?, ?> res = http.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            return textOf(res);
        } catch (RestClientResponseException e) {
            String text = e.getResponseBodyAsString();
            log.warn("AI request failed: {} {}", e.getStatusCode(),
                    text.length() > 300 ? text.substring(0, 300) : text);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    e.getStatusCode().value() == 429
                            ? "The AI is busy right now. Please try again in a minute."
                            : "AI import is unavailable right now.");
        } catch (RestClientException e) {
            log.warn("AI request failed: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI import is unavailable right now.");
        }
    }

    // candidates[0].content.parts[*].text (skipping "thought" parts)
    private static String textOf(Map<?, ?> res) {
        StringBuilder out = new StringBuilder();
        if (res != null && res.get("candidates") instanceof List<?> cands && !cands.isEmpty()
                && cands.get(0) instanceof Map<?, ?> cand
                && cand.get("content") instanceof Map<?, ?> content
                && content.get("parts") instanceof List<?> parts) {
            for (Object p : parts) {
                if (p instanceof Map<?, ?> part && part.get("text") instanceof String t
                        && !Boolean.TRUE.equals(part.get("thought"))) {
                    out.append(t);
                }
            }
        }
        if (out.length() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI returned no answer. Please try again.");
        }
        return out.toString();
    }
}
