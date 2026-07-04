package br.com.dwcore.acadflow_api.ai.provider;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import org.springframework.stereotype.Component;

@Component
public class MockLlmProvider implements LlmProvider {

    static final String DIAGNOSTIC_JSON = """
            {
              "score": 72,
              "strengths": ["Tema bem definido", "Objetivos claros"],
              "gaps": ["Abstract incompleto", "Palavras-chave insuficientes"],
              "suggestions": ["Adicionar mais detalhes no abstract", "Revisar palavras-chave"]
            }
            """;

    static final String CHAPTER_DIAGNOSTIC_JSON = """
            {
              "score": 84,
              "strengths": ["Linguagem formal", "Boa estrutura de parágrafos"],
              "weaknesses": ["Referências insuficientes", "Conclusão superficial"],
              "suggestions": ["Adicionar mais citações", "Expandir a conclusão"],
              "metrics": {
                "clarity": 80,
                "academicLanguage": 90,
                "coherence": 82,
                "references": 55,
                "structure": 88
              }
            }
            """;

    static final String SUGGESTION_JSON = """
            {
              "issues": [
                {
                  "type": "CLARITY",
                  "severity": "MEDIUM",
                  "comment": "Frase extensa e de difícil compreensão",
                  "suggestion": "Divida em frases menores e mais diretas"
                }
              ],
              "summary": "O trecho apresenta clareza moderada e pode ser melhorado com frases mais objetivas."
            }
            """;

    @Override
    public AiProvider provider() {
        return AiProvider.MOCK;
    }

    @Override
    public String modelName() {
        return "mock-v1";
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        if (request.userMessage().startsWith("SUGESTÕES PARA TRECHO:")) {
            int in = request.userMessage().length() / 4 + 1;
            int out = SUGGESTION_JSON.length() / 4 + 1;
            return new LlmResponse(SUGGESTION_JSON, in, out, modelName());
        }
        if (request.userMessage().startsWith("DIAGNÓSTICO DE CAPÍTULO:")) {
            int in = request.userMessage().length() / 4 + 1;
            int out = CHAPTER_DIAGNOSTIC_JSON.length() / 4 + 1;
            return new LlmResponse(CHAPTER_DIAGNOSTIC_JSON, in, out, modelName());
        }
        if (request.userMessage().startsWith("ANÁLISE ESTRUTURAL:")) {
            int in = request.userMessage().length() / 4 + 1;
            int out = DIAGNOSTIC_JSON.length() / 4 + 1;
            return new LlmResponse(DIAGNOSTIC_JSON, in, out, modelName());
        }
        String content = "[MOCK] Análise simulada para: " + request.userMessage();
        int in = request.userMessage().length() / 4 + 1;
        int out = content.length() / 4 + 1;
        return new LlmResponse(content, in, out, modelName());
    }
}
