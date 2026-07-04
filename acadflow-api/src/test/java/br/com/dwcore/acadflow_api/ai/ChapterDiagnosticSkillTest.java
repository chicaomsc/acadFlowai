package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.ai.service.AiGatewayService;
import br.com.dwcore.acadflow_api.ai.skill.ChapterDiagnosticSkill;
import br.com.dwcore.acadflow_api.chapter.domain.Chapter;
import br.com.dwcore.acadflow_api.chapter.domain.ChapterStatus;
import br.com.dwcore.acadflow_api.chapter.domain.ChapterType;
import br.com.dwcore.acadflow_api.chapter.repository.ChapterRepository;
import br.com.dwcore.acadflow_api.project.domain.Project;
import br.com.dwcore.acadflow_api.project.repository.ProjectRepository;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.domain.UserPlan;
import br.com.dwcore.acadflow_api.user.domain.UserRole;
import br.com.dwcore.acadflow_api.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChapterDiagnosticSkillTest {

    @Mock
    private AiGatewayService gatewayService;

    @Mock
    private UserService userService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ChapterRepository chapterRepository;

    private ChapterDiagnosticSkill skill;

    @BeforeEach
    void setUp() {
        skill = new ChapterDiagnosticSkill(
                gatewayService, userService, projectRepository, chapterRepository);
    }

    private User user() {
        return User.builder().id(UUID.randomUUID()).email("u@test.com")
                .plan(UserPlan.FREE).role(UserRole.STUDENT).build();
    }

    private Project project() {
        return Project.builder().id(UUID.randomUUID())
                .title("TCC de Engenharia")
                .theme("Impacto da IA na educação")
                .build();
    }

    private Chapter chapter(Project project, String content) {
        return Chapter.builder()
                .id(UUID.randomUUID())
                .project(project)
                .title("Revisão de Literatura")
                .type(ChapterType.THEORETICAL_FOUNDATION)
                .status(ChapterStatus.WRITING)
                .orderIndex(2)
                .wordCount(content != null ? content.split("\\s+").length : 0)
                .targetWordCount(3000)
                .level(1)
                .content(content)
                .build();
    }

    private String validContent() {
        return "A inteligência artificial tem transformado profundamente o campo da educação, "
                + "permitindo abordagens personalizadas e adaptativas de ensino. Pesquisas recentes "
                + "demonstram que sistemas baseados em IA podem aumentar significativamente o "
                + "desempenho dos alunos ao identificar lacunas no aprendizado.";
    }

    private String validDiagnosticJson() {
        return """
                {"score":84,"strengths":["Linguagem formal"],"weaknesses":["Poucas referências"],
                "suggestions":["Adicionar citações"],
                "metrics":{"clarity":80,"academicLanguage":90,"coherence":82,"references":55,"structure":88}}
                """;
    }

    @Test
    void diagnose_shouldReturnParsedResponseOnSuccess() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, validContent());

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));
        when(gatewayService.executeRaw(any(), any(), eq(AiSkillId.CHAPTER_DIAGNOSTIC),
                anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validDiagnosticJson(), 80, 120, "mock-v1"));

        ChapterDiagnosticResponse result = skill.diagnose(
                project.getId(), ch.getId(), "u@test.com");

        assertThat(result.getScore()).isEqualTo(84);
        assertThat(result.getStrengths()).containsExactly("Linguagem formal");
        assertThat(result.getWeaknesses()).containsExactly("Poucas referências");
        assertThat(result.getSuggestions()).containsExactly("Adicionar citações");
        assertThat(result.getMetrics()).isNotNull();
        assertThat(result.getMetrics().getClarity()).isEqualTo(80);
        assertThat(result.getMetrics().getAcademicLanguage()).isEqualTo(90);
        assertThat(result.getMetrics().getCoherence()).isEqualTo(82);
        assertThat(result.getMetrics().getReferences()).isEqualTo(55);
        assertThat(result.getMetrics().getStructure()).isEqualTo(88);
    }

    @Test
    void diagnose_shouldPassSkillIdAndTemperatureToGateway() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, validContent());

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validDiagnosticJson(), 80, 120, "mock-v1"));

        skill.diagnose(project.getId(), ch.getId(), "u@test.com");

        verify(gatewayService).executeRaw(
                eq(project), eq(user), eq(AiSkillId.CHAPTER_DIAGNOSTIC),
                anyString(), anyString(), eq(1000), eq(0.2));
    }

    @Test
    void diagnose_shouldBuildUserMessageWithChapterPrefix() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, validContent());

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validDiagnosticJson(), 80, 120, "mock-v1"));

        skill.diagnose(project.getId(), ch.getId(), "u@test.com");

        verify(gatewayService).executeRaw(any(), any(), any(), anyString(),
                argThat(msg -> msg.startsWith("DIAGNÓSTICO DE CAPÍTULO:")), anyInt(), anyDouble());
    }

    @Test
    void diagnose_shouldThrowWhenContentIsBlank() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, "   ");

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), ch.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("conteúdo");
    }

    @Test
    void diagnose_shouldThrowWhenContentIsNull() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, null);

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), ch.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("conteúdo");
    }

    @Test
    void diagnose_shouldThrowWhenContentIsTooShort() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, "Texto curto.");

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), ch.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("100 caracteres");
    }

    @Test
    void diagnose_shouldThrowResourceNotFoundWhenChapterNotInProject() {
        User user = user();
        Project project = project();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skill.diagnose(project.getId(), UUID.randomUUID(), "u@test.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado");
    }

    @Test
    void diagnose_shouldThrowResourceNotFoundWhenProjectNotOwnedByUser() {
        User user = user();
        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skill.diagnose(UUID.randomUUID(), UUID.randomUUID(), "u@test.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Projeto não encontrado");
    }

    @Test
    void diagnose_shouldThrowWhenQuotaExceeded() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, validContent());

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenThrow(new BusinessException("Limite diário de uso de IA atingido."));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), ch.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("diário");
    }

    @Test
    void diagnose_shouldThrowBusinessExceptionOnInvalidJsonResponse() {
        User user = user();
        Project project = project();
        Chapter ch = chapter(project, validContent());

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.of(ch));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse("Não posso ajudar com isso.", 10, 15, "mock-v1"));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), ch.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("formato inválido");
    }

    @Test
    void parseResponse_shouldStripMarkdownCodeBlocksBeforeParsing() {
        String wrapped = """
                ```json
                {"score":75,"strengths":["Ok"],"weaknesses":[],"suggestions":[],
                "metrics":{"clarity":70,"academicLanguage":80,"coherence":75,"references":60,"structure":80}}
                ```""";
        ChapterDiagnosticResponse result = skill.parseResponse(wrapped);
        assertThat(result.getScore()).isEqualTo(75);
        assertThat(result.getStrengths()).containsExactly("Ok");
        assertThat(result.getMetrics().getClarity()).isEqualTo(70);
    }

    @Test
    void parseResponse_shouldHandlePlainJson() {
        String plain = """
                {"score":60,"strengths":[],"weaknesses":["Sem conclusão"],"suggestions":["Adicionar"],
                "metrics":{"clarity":55,"academicLanguage":65,"coherence":60,"references":40,"structure":70}}
                """;
        ChapterDiagnosticResponse result = skill.parseResponse(plain);
        assertThat(result.getScore()).isEqualTo(60);
        assertThat(result.getWeaknesses()).containsExactly("Sem conclusão");
        assertThat(result.getMetrics().getReferences()).isEqualTo(40);
    }
}
