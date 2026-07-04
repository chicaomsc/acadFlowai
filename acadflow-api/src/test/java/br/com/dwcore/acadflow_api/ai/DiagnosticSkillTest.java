package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.dto.AiDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.ai.service.AiGatewayService;
import br.com.dwcore.acadflow_api.ai.skill.DiagnosticSkill;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiagnosticSkillTest {

    @Mock
    private AiGatewayService gatewayService;

    @Mock
    private UserService userService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ChapterRepository chapterRepository;

    private DiagnosticSkill skill;

    @BeforeEach
    void setUp() {
        skill = new DiagnosticSkill(gatewayService, userService, projectRepository, chapterRepository);
    }

    private User user() {
        return User.builder().id(UUID.randomUUID()).email("u@test.com")
                .plan(UserPlan.FREE).role(UserRole.STUDENT).build();
    }

    private Project validProject() {
        return Project.builder().id(UUID.randomUUID())
                .title("TCC de Engenharia")
                .theme("Impacto da IA na educação")
                .build();
    }

    private Chapter chapter(Project project, String title) {
        return Chapter.builder().id(UUID.randomUUID()).project(project)
                .title(title).type(ChapterType.INTRODUCTION)
                .status(ChapterStatus.WRITING)
                .orderIndex(1).wordCount(500).targetWordCount(2000).level(1)
                .build();
    }

    private String validDiagnosticJson() {
        return """
                {"score":75,"strengths":["Tema claro"],"gaps":["Abstract ausente"],"suggestions":["Adicionar abstract"]}
                """;
    }

    @Test
    void diagnose_shouldReturnParsedResponseOnSuccess() {
        User user = user();
        Project project = validProject();
        Chapter ch = chapter(project, "Introdução");

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByProjectIdOrderByOrderIndexAsc(any())).thenReturn(List.of(ch));
        when(gatewayService.executeRaw(any(), any(), eq(AiSkillId.DIAGNOSTIC), anyString(), anyInt()))
                .thenReturn(new LlmResponse(validDiagnosticJson(), 50, 80, "mock-v1"));

        AiDiagnosticResponse result = skill.diagnose(project.getId(), "u@test.com");

        assertThat(result.getScore()).isEqualTo(75);
        assertThat(result.getStrengths()).containsExactly("Tema claro");
        assertThat(result.getGaps()).containsExactly("Abstract ausente");
        assertThat(result.getSuggestions()).containsExactly("Adicionar abstract");
    }

    @Test
    void diagnose_shouldPassSkillIdDiagnosticToGateway() {
        User user = user();
        Project project = validProject();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByProjectIdOrderByOrderIndexAsc(any())).thenReturn(List.of(chapter(project, "Intro")));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyInt()))
                .thenReturn(new LlmResponse(validDiagnosticJson(), 50, 80, "mock-v1"));

        skill.diagnose(project.getId(), "u@test.com");

        verify(gatewayService).executeRaw(
                eq(project), eq(user), eq(AiSkillId.DIAGNOSTIC), anyString(), eq(800));
    }

    @Test
    void diagnose_shouldThrowWhenTitleIsBlank() {
        User user = user();
        Project project = Project.builder().id(UUID.randomUUID())
                .title("").theme("Tema válido").build();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("título e tema");
    }

    @Test
    void diagnose_shouldThrowWhenThemeIsNull() {
        User user = user();
        Project project = Project.builder().id(UUID.randomUUID())
                .title("TCC válido").theme(null).build();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("título e tema");
    }

    @Test
    void diagnose_shouldThrowWhenProjectHasNoChapters() {
        User user = user();
        Project project = validProject();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByProjectIdOrderByOrderIndexAsc(any())).thenReturn(List.of());

        assertThatThrownBy(() -> skill.diagnose(project.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("pelo menos um capítulo");
    }

    @Test
    void diagnose_shouldThrowResourceNotFoundWhenProjectNotOwned() {
        User user = user();
        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skill.diagnose(UUID.randomUUID(), "u@test.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void diagnose_shouldThrowWhenQuotaExceeded() {
        User user = user();
        Project project = validProject();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByProjectIdOrderByOrderIndexAsc(any())).thenReturn(List.of(chapter(project, "Intro")));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyInt()))
                .thenThrow(new BusinessException("Limite diário de uso de IA atingido."));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("diário");
    }

    @Test
    void diagnose_shouldThrowBusinessExceptionOnInvalidJsonResponse() {
        User user = user();
        Project project = validProject();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByProjectIdOrderByOrderIndexAsc(any())).thenReturn(List.of(chapter(project, "Intro")));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyInt()))
                .thenReturn(new LlmResponse("Desculpe, não consigo ajudar com isso.", 10, 15, "mock-v1"));

        assertThatThrownBy(() -> skill.diagnose(project.getId(), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("formato inválido");
    }

    @Test
    void parseResponse_shouldStripMarkdownCodeBlocksBeforeParsing() {
        String wrapped = "```json\n{\"score\":80,\"strengths\":[\"Ok\"],\"gaps\":[],\"suggestions\":[]}\n```";
        AiDiagnosticResponse result = skill.parseResponse(wrapped);
        assertThat(result.getScore()).isEqualTo(80);
        assertThat(result.getStrengths()).containsExactly("Ok");
    }

    @Test
    void parseResponse_shouldHandlePlainJsonWithoutMarkdown() {
        String plain = "{\"score\":60,\"strengths\":[],\"gaps\":[\"Sem resumo\"],\"suggestions\":[\"Adicionar\"]}";
        AiDiagnosticResponse result = skill.parseResponse(plain);
        assertThat(result.getScore()).isEqualTo(60);
        assertThat(result.getGaps()).containsExactly("Sem resumo");
    }

    @Test
    void diagnose_shouldBuildUserMessageContainingAnalysisPrefix() {
        User user = user();
        Project project = validProject();

        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByProjectIdOrderByOrderIndexAsc(any())).thenReturn(List.of(chapter(project, "Intro")));
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyInt()))
                .thenReturn(new LlmResponse(validDiagnosticJson(), 50, 80, "mock-v1"));

        skill.diagnose(project.getId(), "u@test.com");

        verify(gatewayService).executeRaw(any(), any(), any(),
                argThat(msg -> msg.startsWith("ANÁLISE ESTRUTURAL:")), anyInt());
    }
}
