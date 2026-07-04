package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.dto.AiDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmRequest;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.ai.provider.MockLlmProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MockLlmProviderTest {

    private final MockLlmProvider provider = new MockLlmProvider();
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void complete_shouldReturnValidDiagnosticJsonWhenMessageStartsWithAnalysisPrefix() throws Exception {
        LlmRequest request = new LlmRequest(
                "system prompt",
                "ANÁLISE ESTRUTURAL:\nTítulo: TCC\nTema: IA na educação\n",
                800, 0.3);

        LlmResponse response = provider.complete(request);

        assertThat(response.content()).isNotBlank();
        AiDiagnosticResponse diag = mapper.readValue(response.content().trim(), AiDiagnosticResponse.class);
        assertThat(diag.getScore()).isBetween(0, 100);
        assertThat(diag.getStrengths()).isNotNull().isNotEmpty();
        assertThat(diag.getGaps()).isNotNull();
        assertThat(diag.getSuggestions()).isNotNull();
    }

    @Test
    void complete_shouldReturnTextResponseForNonDiagnosticRequest() {
        LlmRequest request = new LlmRequest("system", "Qual a capital do Brasil?", 100, 0.3);

        LlmResponse response = provider.complete(request);

        assertThat(response.content()).contains("[MOCK]");
    }

    @Test
    void complete_shouldReturnPositiveTokenCounts() {
        LlmRequest request = new LlmRequest("system", "ANÁLISE ESTRUTURAL:\nTítulo: TCC", 800, 0.3);

        LlmResponse response = provider.complete(request);

        assertThat(response.inputTokens()).isPositive();
        assertThat(response.outputTokens()).isPositive();
    }

    @Test
    void complete_shouldReturnModelUsed() {
        LlmRequest request = new LlmRequest("system", "ANÁLISE ESTRUTURAL:\nTítulo: TCC", 800, 0.3);

        LlmResponse response = provider.complete(request);

        assertThat(response.modelUsed()).isEqualTo("mock-v1");
    }

    @Test
    void provider_shouldReturnMockEnum() {
        assertThat(provider.provider().name()).isEqualTo("MOCK");
    }

    @Test
    void complete_shouldReturnValidChapterDiagnosticJsonWhenMessageStartsWithChapterPrefix() throws Exception {
        LlmRequest request = new LlmRequest(
                "system prompt",
                "DIAGNÓSTICO DE CAPÍTULO:\nTema: IA na educação\nCapítulo: Introdução\n",
                1000, 0.2);

        LlmResponse response = provider.complete(request);

        assertThat(response.content()).isNotBlank();
        ChapterDiagnosticResponse diag = mapper.readValue(response.content().trim(), ChapterDiagnosticResponse.class);
        assertThat(diag.getScore()).isBetween(0, 100);
        assertThat(diag.getStrengths()).isNotNull().isNotEmpty();
        assertThat(diag.getWeaknesses()).isNotNull();
        assertThat(diag.getSuggestions()).isNotNull();
        assertThat(diag.getMetrics()).isNotNull();
        assertThat(diag.getMetrics().getClarity()).isBetween(0, 100);
        assertThat(diag.getMetrics().getAcademicLanguage()).isBetween(0, 100);
        assertThat(diag.getMetrics().getCoherence()).isBetween(0, 100);
        assertThat(diag.getMetrics().getReferences()).isBetween(0, 100);
        assertThat(diag.getMetrics().getStructure()).isBetween(0, 100);
    }

    @Test
    void complete_shouldReturnValidSuggestionJsonWhenMessageStartsWithSuggestionPrefix() throws Exception {
        LlmRequest request = new LlmRequest(
                "system prompt",
                "SUGESTÕES PARA TRECHO:\nTrecho selecionado:\nA IA tem impacto na educação.\n",
                1200, 0.2);

        LlmResponse response = provider.complete(request);

        assertThat(response.content()).isNotBlank();
        SelectionSuggestionResponse suggestion = mapper.readValue(
                response.content().trim(), SelectionSuggestionResponse.class);
        assertThat(suggestion.getIssues()).isNotNull().isNotEmpty();
        assertThat(suggestion.getIssues().get(0).getType()).isNotNull();
        assertThat(suggestion.getIssues().get(0).getSeverity()).isNotNull();
        assertThat(suggestion.getIssues().get(0).getComment()).isNotBlank();
        assertThat(suggestion.getIssues().get(0).getSuggestion()).isNotBlank();
        assertThat(suggestion.getSummary()).isNotBlank();
        assertThat(response.modelUsed()).isEqualTo("mock-v1");
    }

    @Test
    void complete_shouldReturnPositiveTokenCountsForChapterDiagnostic() {
        LlmRequest request = new LlmRequest(
                "system", "DIAGNÓSTICO DE CAPÍTULO:\nCapítulo: Metodologia", 1000, 0.2);

        LlmResponse response = provider.complete(request);

        assertThat(response.inputTokens()).isPositive();
        assertThat(response.outputTokens()).isPositive();
        assertThat(response.modelUsed()).isEqualTo("mock-v1");
    }
}
