package br.com.dwcore.acadflow_api.ai.skill;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.ai.service.AiGatewayService;
import br.com.dwcore.acadflow_api.chapter.domain.Chapter;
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
public class ChapterDiagnosticSkill {

    private static final int MAX_OUTPUT_TOKENS = 1000;
    private static final double TEMPERATURE = 0.2;
    private static final int MIN_CONTENT_LENGTH = 100;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AiGatewayService gatewayService;
    private final UserService userService;
    private final ProjectRepository projectRepository;
    private final ChapterRepository chapterRepository;

    public ChapterDiagnosticResponse diagnose(UUID projectId, UUID chapterId, String userEmail) {
        User user = userService.findEntityByEmail(userEmail);
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Projeto não encontrado"));

        Chapter chapter = chapterRepository.findByIdAndProjectId(chapterId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Capítulo não encontrado"));

        validateGate(chapter);

        String systemPrompt = buildSystemPrompt();
        String userMessage = buildUserMessage(project, chapter);

        LlmResponse response = gatewayService.executeRaw(
                project, user, AiSkillId.CHAPTER_DIAGNOSTIC,
                systemPrompt, userMessage, MAX_OUTPUT_TOKENS, TEMPERATURE);

        return parseResponse(response.content());
    }

    private void validateGate(Chapter chapter) {
        if (chapter.getContent() == null || chapter.getContent().isBlank()) {
            throw new BusinessException("O capítulo precisa ter conteúdo para o diagnóstico.");
        }
        if (chapter.getContent().trim().length() < MIN_CONTENT_LENGTH) {
            throw new BusinessException(
                    "O capítulo precisa ter pelo menos 100 caracteres para o diagnóstico.");
        }
    }

    private String buildSystemPrompt() {
        return """
                Você é um orientador acadêmico.
                Você NÃO escreve capítulos.
                Você NÃO reescreve textos.
                Você apenas analisa.
                Retorne JSON.
                Nunca utilize markdown.
                Nunca gere citações.
                Nunca invente referências.""";
    }

    private String buildUserMessage(Project project, Chapter chapter) {
        StringBuilder sb = new StringBuilder("DIAGNÓSTICO DE CAPÍTULO:\n");
        if (project.getTheme() != null)
            sb.append("Tema do projeto: ").append(project.getTheme()).append("\n");
        sb.append("Capítulo: ").append(chapter.getTitle()).append("\n");
        sb.append("Tipo: ").append(chapter.getType()).append("\n");
        sb.append("Palavras: ").append(chapter.getWordCount()).append("\n");
        sb.append("\nConteúdo:\n").append(chapter.getContent()).append("\n");
        sb.append("""

                INSTRUÇÕES:
                Retorne EXCLUSIVAMENTE este JSON:
                {"score":<0-100>,"strengths":[...],"weaknesses":[...],"suggestions":[...],\
                "metrics":{"clarity":<0-100>,"academicLanguage":<0-100>,"coherence":<0-100>,\
                "references":<0-100>,"structure":<0-100>}}""");
        return sb.toString();
    }

    public ChapterDiagnosticResponse parseResponse(String content) {
        String json = content.trim();
        if (json.startsWith("```")) {
            int firstNewline = json.indexOf('\n');
            int lastBacktick = json.lastIndexOf("```");
            if (firstNewline > 0 && lastBacktick > firstNewline) {
                json = json.substring(firstNewline + 1, lastBacktick).trim();
            }
        }
        try {
            return MAPPER.readValue(json, ChapterDiagnosticResponse.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException("Resposta da IA em formato inválido. Tente novamente.");
        }
    }
}
