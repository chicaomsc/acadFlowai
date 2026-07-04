package br.com.dwcore.acadflow_api.ai.provider;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@SuppressWarnings("unused")
public class ClaudeLlmProvider implements LlmProvider {

    private final String apiKey;
    private final String baseUrl;
    private final String modelHaiku;
    private final String modelSonnet;

    public ClaudeLlmProvider(
            @Value("${app.ai.claude.api-key:}") String apiKey,
            @Value("${app.ai.claude.base-url:https://api.anthropic.com}") String baseUrl,
            @Value("${app.ai.claude.model-haiku:claude-haiku-4-5-20251001}") String modelHaiku,
            @Value("${app.ai.claude.model-sonnet:claude-sonnet-4-6}") String modelSonnet) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.modelHaiku = modelHaiku;
        this.modelSonnet = modelSonnet;
    }

    @Override
    public AiProvider provider() {
        return AiProvider.CLAUDE;
    }

    @Override
    public String modelName() {
        return modelSonnet;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        throw new UnsupportedOperationException("ClaudeLlmProvider not yet implemented");
    }
}
