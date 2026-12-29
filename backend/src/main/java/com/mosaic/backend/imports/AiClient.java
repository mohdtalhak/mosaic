package com.mosaic.backend.imports;

/** Anything that can turn a prompt into a JSON answer. Gemini today, something else later. */
public interface AiClient {

    boolean isEnabled();

    /** Returns the raw JSON text the model answered with. */
    String generateJson(String systemInstruction, String userMessage);
}
