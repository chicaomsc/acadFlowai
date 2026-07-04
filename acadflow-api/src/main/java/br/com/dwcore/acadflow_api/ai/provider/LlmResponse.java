package br.com.dwcore.acadflow_api.ai.provider;

public record LlmResponse(
        String content,
        int inputTokens,
        int outputTokens,
        String modelUsed
) {
}
