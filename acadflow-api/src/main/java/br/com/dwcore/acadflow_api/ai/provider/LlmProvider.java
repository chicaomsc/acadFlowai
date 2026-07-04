package br.com.dwcore.acadflow_api.ai.provider;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;

public interface LlmProvider {

    LlmResponse complete(LlmRequest request);

    AiProvider provider();

    String modelName();
}
