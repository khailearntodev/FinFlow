package com.finflow.core.wealth.ai;

public interface LlmProviderClient {
    String providerName();

    String modelName();

    boolean isConfigured();

    /**
     * Gọi LLM và trả về chuỗi JSON thuần (có thể kèm markdown fence để caller tự bóc).
     */
    String generateStructuredJson(String systemPrompt, String userPrompt);
}
