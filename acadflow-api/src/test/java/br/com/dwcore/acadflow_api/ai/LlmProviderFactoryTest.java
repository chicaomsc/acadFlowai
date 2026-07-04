package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import br.com.dwcore.acadflow_api.ai.provider.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LlmProviderFactoryTest {

    private LlmProviderFactory factory(String provider) {
        MockLlmProvider mock = new MockLlmProvider();
        ClaudeLlmProvider claude = new ClaudeLlmProvider("key", "http://api", "haiku", "sonnet");
        LlmProviderFactory f = new LlmProviderFactory(List.of(mock, claude));
        ReflectionTestUtils.setField(f, "configuredProvider", provider);
        return f;
    }

    @Test
    void getProvider_shouldReturnMockWhenConfiguredAsMock() {
        LlmProvider provider = factory("MOCK").getProvider();
        assertThat(provider.provider()).isEqualTo(AiProvider.MOCK);
    }

    @Test
    void getProvider_shouldReturnClaudeWhenConfiguredAsClaude() {
        LlmProvider provider = factory("CLAUDE").getProvider();
        assertThat(provider.provider()).isEqualTo(AiProvider.CLAUDE);
    }

    @Test
    void getProvider_shouldThrowWhenConfiguredProviderNotRegistered() {
        MockLlmProvider mock = new MockLlmProvider();
        LlmProviderFactory f = new LlmProviderFactory(List.of(mock));
        ReflectionTestUtils.setField(f, "configuredProvider", "OPENAI");

        assertThatThrownBy(f::getProvider)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OPENAI");
    }

    @Test
    void getProvider_shouldThrowOnInvalidProviderName() {
        assertThatThrownBy(() -> factory("INVALID").getProvider())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mockProvider_shouldReportCorrectModelName() {
        assertThat(new MockLlmProvider().modelName()).isEqualTo("mock-v1");
    }

    @Test
    void claudeProvider_shouldReportSonnetAsModelName() {
        ClaudeLlmProvider claude = new ClaudeLlmProvider("key", "http://api", "haiku", "sonnet");
        assertThat(claude.modelName()).isEqualTo("sonnet");
    }
}
