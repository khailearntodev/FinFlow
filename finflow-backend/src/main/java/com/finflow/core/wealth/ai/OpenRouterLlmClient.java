package com.finflow.core.wealth.ai;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Component
@Order(3)
public class OpenRouterLlmClient implements LlmProviderClient {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";

    @Value("${finflow.ai.openrouter.api-key:}")
    private String apiKey;

    @Value("${finflow.ai.openrouter.model:google/gemini-2.0-flash-exp:free}")
    private String model;

    private final RestTemplate restTemplate;

    public OpenRouterLlmClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(25000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public String providerName() {
        return "OPENROUTER";
    }

    @Override
    public String modelName() {
        return model;
    }

    @Override
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Override
    public String generateStructuredJson(String systemPrompt, String userPrompt) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey.trim());
        headers.set("X-Title", "FinFlow");

        Map<String, Object> body = Map.of(
                "model", model.trim(),
                "temperature", 0.3,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        ResponseEntity<String> response = restTemplate.postForEntity(OPENROUTER_URL, new HttpEntity<>(body, headers), String.class);
        try {
            JsonNode root = MAPPER.readTree(response.getBody());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                throw new IllegalStateException("Empty OpenRouter response");
            }
            return content.asText();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse OpenRouter response", ex);
        }
    }
}
