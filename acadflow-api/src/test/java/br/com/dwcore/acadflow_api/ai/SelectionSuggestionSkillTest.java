package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.dto.SelectionIssue;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionRequest;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.ai.service.AiGatewayService;
import br.com.dwcore.acadflow_api.ai.skill.SelectionSuggestionSkill;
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
class SelectionSuggestionSkillTest {

    @Mock private AiGatewayService gatewayService;
    @Mock private UserService userService;
    @Mock private ProjectRepository projectRepository;
    @Mock private ChapterRepository chapterRepository;

    private SelectionSuggestionSkill skill;

    @BeforeEach
    void setUp() {
        skill = new SelectionSuggestionSkill(
                gatewayService, userService, projectRepository, chapterRepository);
    }

    private User user() {
        return User.builder().id(UUID.randomUUID()).email("u@test.com")
                .plan(UserPlan.FREE).role(UserRole.STUDENT).build();
    }

    private Project project() {
        return Project.builder().id(UUID.randomUUID()).title("TCC").theme("IA na saúde").build();
    }

    private String validText() {
        return "A utilização de modelos de linguagem no contexto acadêmico levanta questões éticas.";
    }

    private SelectionSuggestionRequest request(String selected, String before, String after) {
        return new SelectionSuggestionRequest(selected, before, after);
    }

    private String validJson() {
        return """
                {"issues":[{"type":"CLARITY","severity":"MEDIUM",
                "comment":"Frase longa","suggestion":"Divida em frases menores"}],
                "summary":"Texto com clareza moderada."}
                """;
    }

    private void mockHappyPath(User user, Project project) {
        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any()))
                .thenReturn(Optional.of(br.com.dwcore.acadflow_api.chapter.domain.Chapter.builder()
                        .id(UUID.randomUUID()).build()));
    }

    @Test
    void suggest_shouldReturnParsedResponseOnSuccess() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        when(gatewayService.executeRaw(any(), any(), eq(AiSkillId.SELECTED_TEXT_SUGGESTION),
                anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validJson(), 40, 80, "mock-v1"));

        SelectionSuggestionResponse result = skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com");

        assertThat(result.getIssues()).hasSize(1);
        assertThat(result.getIssues().get(0).getType()).isEqualTo(SelectionIssue.Type.CLARITY);
        assertThat(result.getIssues().get(0).getSeverity()).isEqualTo(SelectionIssue.Severity.MEDIUM);
        assertThat(result.getIssues().get(0).getComment()).isEqualTo("Frase longa");
        assertThat(result.getIssues().get(0).getSuggestion()).isEqualTo("Divida em frases menores");
        assertThat(result.getSummary()).isEqualTo("Texto com clareza moderada.");
    }

    @Test
    void suggest_shouldPassCorrectSkillIdTemperatureAndMaxTokens() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validJson(), 40, 80, "mock-v1"));

        skill.suggest(project.getId(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com");

        verify(gatewayService).executeRaw(
                eq(project), eq(user), eq(AiSkillId.SELECTED_TEXT_SUGGESTION),
                anyString(), anyString(), eq(1200), eq(0.2));
    }

    @Test
    void suggest_shouldBuildUserMessageWithSuggestionPrefix() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validJson(), 40, 80, "mock-v1"));

        skill.suggest(project.getId(), UUID.randomUUID(),
                request(validText(), "contexto antes", "contexto depois"), "u@test.com");

        verify(gatewayService).executeRaw(any(), any(), any(), anyString(),
                argThat(msg -> msg.startsWith("SUGESTÕES PARA TRECHO:")
                        && msg.contains("contexto antes")
                        && msg.contains("contexto depois")), anyInt(), anyDouble());
    }

    @Test
    void suggest_shouldSucceedWithNullContext() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validJson(), 40, 80, "mock-v1"));

        SelectionSuggestionResponse result = skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com");

        assertThat(result).isNotNull();
    }

    @Test
    void suggest_shouldThrowWhenSelectedTextIsNull() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(null, null, null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("40 caracteres");
    }

    @Test
    void suggest_shouldThrowWhenSelectedTextIsBlank() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request("   ", null, null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("40 caracteres");
    }

    @Test
    void suggest_shouldThrowWhenSelectedTextIsTooShort() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request("Texto curto.", null, null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("40 caracteres");
    }

    @Test
    void suggest_shouldThrowWhenSelectedTextIsTooLong() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request("x".repeat(2001), null, null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("2000 caracteres");
    }

    @Test
    void suggest_shouldThrowWhenContextBeforeExceedsLimit() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), "y".repeat(1001), null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("contexto anterior");
    }

    @Test
    void suggest_shouldThrowWhenContextAfterExceedsLimit() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), null, "z".repeat(1001)), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("contexto posterior");
    }

    @Test
    void suggest_shouldThrowResourceNotFoundWhenChapterNotInProject() {
        User user = user();
        Project project = project();
        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.of(project));
        when(chapterRepository.findByIdAndProjectId(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Capítulo não encontrado");
    }

    @Test
    void suggest_shouldThrowResourceNotFoundWhenProjectNotOwnedByUser() {
        User user = user();
        when(userService.findEntityByEmail(anyString())).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skill.suggest(
                UUID.randomUUID(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Projeto não encontrado");
    }

    @Test
    void suggest_shouldThrowWhenQuotaExceeded() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenThrow(new BusinessException("Limite diário de uso de IA atingido."));

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("diário");
    }

    @Test
    void suggest_shouldThrowBusinessExceptionOnInvalidJsonResponse() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse("Desculpe, não posso ajudar.", 10, 15, "mock-v1"));

        assertThatThrownBy(() -> skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(validText(), null, null), "u@test.com"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("formato inválido");
    }

    @Test
    void parseResponse_shouldStripMarkdownCodeBlocksBeforeParsing() {
        String wrapped = """
                ```json
                {"issues":[{"type":"GRAMMAR","severity":"LOW",
                "comment":"Vírgula ausente","suggestion":"Adicionar vírgula após inciso"}],
                "summary":"Pequenos ajustes gramaticais necessários."}
                ```""";
        SelectionSuggestionResponse result = skill.parseResponse(wrapped);
        assertThat(result.getIssues()).hasSize(1);
        assertThat(result.getIssues().get(0).getType()).isEqualTo(SelectionIssue.Type.GRAMMAR);
        assertThat(result.getIssues().get(0).getSeverity()).isEqualTo(SelectionIssue.Severity.LOW);
        assertThat(result.getSummary()).isEqualTo("Pequenos ajustes gramaticais necessários.");
    }

    @Test
    void parseResponse_shouldHandlePlainJsonWithMultipleIssues() {
        String plain = """
                {"issues":[
                  {"type":"COHERENCE","severity":"HIGH","comment":"Ideia desconectada","suggestion":"Ligar com conector"},
                  {"type":"ACADEMIC_TONE","severity":"MEDIUM","comment":"Linguagem informal","suggestion":"Formalizar"}
                ],"summary":"Revisão necessária."}
                """;
        SelectionSuggestionResponse result = skill.parseResponse(plain);
        assertThat(result.getIssues()).hasSize(2);
        assertThat(result.getIssues().get(0).getType()).isEqualTo(SelectionIssue.Type.COHERENCE);
        assertThat(result.getIssues().get(1).getType()).isEqualTo(SelectionIssue.Type.ACADEMIC_TONE);
        assertThat(result.getSummary()).isEqualTo("Revisão necessária.");
    }

    @Test
    void suggest_shouldAcceptTextAtExactMinimumLength() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        String exactMinText = "a".repeat(40);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validJson(), 10, 20, "mock-v1"));

        SelectionSuggestionResponse result = skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(exactMinText, null, null), "u@test.com");

        assertThat(result).isNotNull();
    }

    @Test
    void suggest_shouldAcceptTextAtExactMaximumLength() {
        User user = user();
        Project project = project();
        mockHappyPath(user, project);
        String exactMaxText = "a".repeat(2000);
        when(gatewayService.executeRaw(any(), any(), any(), anyString(), anyString(), anyInt(), anyDouble()))
                .thenReturn(new LlmResponse(validJson(), 500, 100, "mock-v1"));

        SelectionSuggestionResponse result = skill.suggest(
                project.getId(), UUID.randomUUID(),
                request(exactMaxText, null, null), "u@test.com");

        assertThat(result).isNotNull();
    }
}
