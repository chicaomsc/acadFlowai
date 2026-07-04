package br.com.dwcore.acadflow_api.ai.skill;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionRequest;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.ai.service.AiGatewayService;
import br.com.dwcore.acadflow_api.chapter.repository.ChapterRepository;
import br.com.dwcore.acadflow_api.project.domain.Project;
import br.com.dwcore.acadflow_api.project.repository.ProjectRepository;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.service.UserService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SelectionSuggestionSkill {

    private static final int MAX_OUTPUT_TOKENS = 1200;
    private static final double TEMPERATURE = 0.2;
    private static final int MIN_TEXT_LENGTH = 40;
    private static final int MAX_TEXT_LENGTH = 2000;
    private static final int MAX_CONTEXT_LENGTH = 1000;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AiGatewayService gatewayService;
    private final UserService userService;
    private final ProjectRepository projectRepository;
    private final ChapterRepository chapterRepository;

    public SelectionSuggestionResponse suggest(UUID projectId, UUID chapterId,
                                               SelectionSuggestionRequest request,
                                               String userEmail) {
        User user = userService.findEntityByEmail(userEmail);
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Projeto não encontrado"));
        chapterRepository.findByIdAndProjectId(chapterId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Capítulo não encontrado"));

        validateRequest(request);

        String systemPrompt = buildSystemPrompt();
        String userMessage = buildUserMessage(request);

        LlmResponse response = gatewayService.executeRaw(
                project, user, AiSkillId.SELECTED_TEXT_SUGGESTION,
                systemPrompt, userMessage, MAX_OUTPUT_TOKENS, TEMPERATURE);

        return parseResponse(response.content());
    }

    private void validateRequest(SelectionSuggestionRequest request) {
        String text = request.getSelectedText();
        if (text == null || text.isBlank()) {
            throw new BusinessException(
                    "O trecho selecionado precisa ter pelo menos 40 caracteres.");
        }
        int len = text.trim().length();
        if (len < MIN_TEXT_LENGTH) {
            throw new BusinessException(
                    "O trecho selecionado precisa ter pelo menos 40 caracteres.");
        }
        if (len > MAX_TEXT_LENGTH) {
            throw new BusinessException(
                    "O trecho selecionado não pode ter mais de 2000 caracteres.");
        }
        String before = request.getSelectionContextBefore();
        if (before != null && before.length() > MAX_CONTEXT_LENGTH) {
            throw new BusinessException(
                    "O contexto anterior não pode ter mais de 1000 caracteres.");
        }
        String after = request.getSelectionContextAfter();
        if (after != null && after.length() > MAX_CONTEXT_LENGTH) {
            throw new BusinessException(
                    "O contexto posterior não pode ter mais de 1000 caracteres.");
        }
    }

    private String buildSystemPrompt() {
        return """
                Você é um orientador acadêmico.
                Faça análise pontual de um trecho de texto.
                NÃO reescreva o trecho completo.
                NÃO gere parágrafos prontos para submissão.
                Apenas aponte problemas e sugira melhorias curtas.
                Retorne JSON puro.
                Sem markdown.""";
    }

    private String buildUserMessage(SelectionSuggestionRequest request) {
        StringBuilder sb = new StringBuilder("SUGESTÕES PARA TRECHO:\n");
        String before = request.getSelectionContextBefore();
        if (before != null && !before.isBlank()) {
            sb.append("Contexto anterior:\n").append(before).append("\n\n");
        }
        sb.append("Trecho selecionado:\n").append(request.getSelectedText()).append("\n");
        String after = request.getSelectionContextAfter();
        if (after != null && !after.isBlank()) {
            sb.append("\nContexto posterior:\n").append(after).append("\n");
        }
        sb.append("""

                INSTRUÇÕES:
                NÃO reescreva o trecho completo.
                Retorne EXCLUSIVAMENTE este JSON:
                {"issues":[{"type":"CLARITY|COHERENCE|ACADEMIC_TONE|GRAMMAR|STRUCTURE",\
                "severity":"LOW|MEDIUM|HIGH","comment":"...","suggestion":"..."}],"summary":"..."}""");
        return sb.toString();
    }

    public SelectionSuggestionResponse parseResponse(String content) {
        String json = content.trim();
        if (json.startsWith("```")) {
            int firstNewline = json.indexOf('\n');
            int lastBacktick = json.lastIndexOf("```");
            if (firstNewline > 0 && lastBacktick > firstNewline) {
                json = json.substring(firstNewline + 1, lastBacktick).trim();
            }
        }
        try {
            return MAPPER.readValue(json, SelectionSuggestionResponse.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException("Resposta da IA em formato inválido. Tente novamente.");
        }
    }
}
