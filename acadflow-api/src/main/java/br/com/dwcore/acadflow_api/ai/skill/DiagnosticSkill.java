package br.com.dwcore.acadflow_api.ai.skill;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.dto.AiDiagnosticResponse;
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

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DiagnosticSkill {

    private static final int MAX_OUTPUT_TOKENS = 800;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AiGatewayService gatewayService;
    private final UserService userService;
    private final ProjectRepository projectRepository;
    private final ChapterRepository chapterRepository;

    public AiDiagnosticResponse diagnose(UUID projectId, String userEmail) {
        User user = userService.findEntityByEmail(userEmail);
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Projeto não encontrado"));

        validateGate(project);

        List<Chapter> chapters = chapterRepository.findByProjectIdOrderByOrderIndexAsc(projectId);

        if (chapters.isEmpty()) {
            throw new BusinessException("O projeto precisa ter pelo menos um capítulo para o diagnóstico.");
        }

        String userMessage = buildUserMessage(project, chapters);
        LlmResponse response = gatewayService.executeRaw(
                project, user, AiSkillId.DIAGNOSTIC, userMessage, MAX_OUTPUT_TOKENS);

        return parseResponse(response.content());
    }

    private void validateGate(Project project) {
        if (project.getTitle() == null || project.getTitle().isBlank()
                || project.getTheme() == null || project.getTheme().isBlank()) {
            throw new BusinessException("O projeto precisa ter título e tema para o diagnóstico.");
        }
    }

    private String buildUserMessage(Project project, List<Chapter> chapters) {
        StringBuilder sb = new StringBuilder("ANÁLISE ESTRUTURAL:\n");
        sb.append("Título: ").append(project.getTitle()).append("\n");
        if (project.getTheme() != null)
            sb.append("Tema: ").append(project.getTheme()).append("\n");
        if (project.getResearchProblem() != null)
            sb.append("Problema de pesquisa: ").append(project.getResearchProblem()).append("\n");
        if (project.getGeneralObjective() != null)
            sb.append("Objetivo geral: ").append(project.getGeneralObjective()).append("\n");
        if (project.getSpecificObjectives() != null)
            sb.append("Objetivos específicos: ").append(project.getSpecificObjectives()).append("\n");
        if (project.getAbstractPt() != null)
            sb.append("Resumo: ").append(project.getAbstractPt()).append("\n");
        if (project.getKeywords() != null)
            sb.append("Palavras-chave: ").append(project.getKeywords()).append("\n");

        sb.append("\nCapítulos:\n");
        for (Chapter ch : chapters) {
            boolean hasContent = ch.getContent() != null && !ch.getContent().isBlank();
            sb.append("- ").append(ch.getTitle())
              .append(" [").append(ch.getType()).append("]")
              .append(" | nível ").append(ch.getLevel());
            if (ch.getParent() != null)
                sb.append(" | sub-capítulo de: ").append(ch.getParent().getTitle());
            sb.append(" | ").append(ch.getWordCount()).append(" palavras")
              .append(" | conteúdo: ").append(hasContent ? "sim" : "não")
              .append("\n");
        }

        sb.append("\nINSTRUÇÕES PARA RESPOSTA:\n");
        sb.append("- Não escreva capítulos nem produza texto acadêmico final\n");
        sb.append("- Analise apenas a estrutura apresentada acima\n");
        sb.append("- Sugestões em bullets curtos e objetivos\n");
        sb.append("- Responda EXCLUSIVAMENTE em JSON:\n");
        sb.append("{\"score\": <0-100>, \"strengths\": [...], \"gaps\": [...], \"suggestions\": [...]}");
        return sb.toString();
    }

    public AiDiagnosticResponse parseResponse(String content) {
        String json = content.trim();
        if (json.startsWith("```")) {
            int firstNewline = json.indexOf('\n');
            int lastBacktick = json.lastIndexOf("```");
            if (firstNewline > 0 && lastBacktick > firstNewline) {
                json = json.substring(firstNewline + 1, lastBacktick).trim();
            }
        }
        try {
            return MAPPER.readValue(json, AiDiagnosticResponse.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException("Resposta da IA em formato inválido. Tente novamente.");
        }
    }
}
