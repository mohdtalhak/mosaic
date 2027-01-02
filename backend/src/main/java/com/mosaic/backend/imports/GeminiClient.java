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
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GeminiClient implements AiClient {

    private static final int TRIES_PER_MODEL = 2;

    private final RestClient http;
    private final boolean enabled;
    private final String apiKey;
    private final String model;
    private final String fallbackModel;
    private final int thinkingBudget;      // -1 = do not send (the model decides); 0 = thinking off
    private final long totalBudgetMs;      // give up after this long in total

    public GeminiClient(@Value("${mosaic.ai.enabled:false}") boolean enabled,
                        @Value("${mosaic.ai.api-key:}") String apiKey,
                        @Value("${mosaic.ai.model:}") String model,
                        @Value("${mosaic.ai.fallback-model:}") String fallbackModel,
                        @Value("${mosaic.ai.thinking-budget:-1}") int thinkingBudget,
                        @Value("${mosaic.ai.timeout-seconds:40}") int timeoutSeconds,
                        @Value("${mosaic.ai.total-budget-seconds:60}") int totalBudgetSeconds) {
        this.enabled = enabled;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        this.fallbackModel = fallbackModel == null ? "" : fallbackModel.trim();
        this.thinkingBudget = thinkingBudget;
        this.totalBudgetMs = Math.max(10, totalBudgetSeconds) * 1000L;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(Math.max(5, timeoutSeconds)));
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
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("temperature", 0);
        config.put("responseMimeType", "application/json");
        if (thinkingBudget >= 0) {
            config.put("thinkingConfig", Map.of("thinkingBudget", thinkingBudget));
        }
        Map<String, Object> body = Map.of(
                "system_instruction", Map.of("parts", List.of(Map.of("text", systemInstruction))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userMessage)))),
                "generationConfig", config);

        List<String> models = fallbackModel.isBlank() || fallbackModel.equals(model)
                ? List.of(model) : List.of(model, fallbackModel);

        long start = System.currentTimeMillis();
        ResponseStatusException last = null;
        for (String m : models) {
            for (int attempt = 1; attempt <= TRIES_PER_MODEL; attempt++) {
                if (System.currentTimeMillis() - start > totalBudgetMs) {
                    log.warn("AI gave up: more than {} ms spent in total", totalBudgetMs);
                    throw last != null ? last : unavailable(503);
                }
                try {
                    String answer = textOf(call(m, body));
                    log.info("AI call ok (model {}, try {}) in {} ms", m, attempt, System.currentTimeMillis() - start);
                    return answer;
                } catch (RestClientResponseException e) {
                    int code = e.getStatusCode().value();
                    String text = e.getResponseBodyAsString();
                    log.warn("AI request failed (model {}, try {}): {} {}", m, attempt, e.getStatusCode(),
                            text.length() > 300 ? text.substring(0, 300) : text);
                    last = unavailable(code);
                    if (code == 429) {
                        break;                      // rate limit: do not hammer this model, try the backup
                    }
                    if (!isTemporary(code)) {
                        throw last;                 // wrong key, wrong model name... retrying will not help
                    }
                    if (attempt < TRIES_PER_MODEL) {
                        pause(attempt * 1500L);
                    }
                } catch (RestClientException e) {
                    log.warn("AI request failed (model {}, try {}): {}", m, attempt, e.getMessage());
                    last = unavailable(503);
                    if (e.getCause() instanceof SocketTimeoutException) {
                        break;                      // it was too slow: another try would be slow too, use the backup
                    }
                    if (attempt < TRIES_PER_MODEL) {
                        pause(attempt * 1500L);
                    }
                }
            }
        }
        throw last != null ? last : unavailable(503);
    }

    private Map<?, ?> call(String modelName, Map<String, Object> body) {
        return http.post()
                .uri("/models/{model}:generateContent", modelName)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
    }

    private static boolean isTemporary(int code) {
        return code == 500 || code == 502 || code == 503 || code == 504;
    }

    private static ResponseStatusException unavailable(int code) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                code == 429 || code == 503
                        ? "The AI is very busy right now. Please try again in a minute."
                        : "The AI is unavailable right now.");
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The AI request was interrupted.");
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