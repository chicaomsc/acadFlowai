package br.com.dwcore.acadflow_api.ai.provider;

public record LlmRequest(
        String systemPrompt,
        String userMessage,
        int maxTokens,
        double temperature
) {
}
