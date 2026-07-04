package br.com.dwcore.acadflow_api.ai.provider;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class LlmProviderFactory {

    @Value("${app.ai.provider:MOCK}")
    private String configuredProvider;

    private final List<LlmProvider> providers;

    public LlmProvider getProvider() {
        AiProvider target = AiProvider.valueOf(configuredProvider.toUpperCase());
        return providers.stream()
                .filter(p -> p.provider() == target)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No LlmProvider registered for: " + target));
    }
}
