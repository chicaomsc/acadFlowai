package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.controller.AiController;
import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import br.com.dwcore.acadflow_api.ai.dto.AiDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.dto.AiQuotaStatusResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmProvider;
import br.com.dwcore.acadflow_api.ai.provider.LlmProviderFactory;
import br.com.dwcore.acadflow_api.ai.service.AiQuotaService;
import br.com.dwcore.acadflow_api.ai.skill.DiagnosticSkill;
import br.com.dwcore.acadflow_api.project.repository.ProjectRepository;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.shared.exception.GlobalExceptionHandler;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.domain.UserPlan;
import br.com.dwcore.acadflow_api.user.domain.UserRole;
import br.com.dwcore.acadflow_api.user.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DiagnoseControllerTest {

    @Mock
    private AiQuotaService quotaService;

    @Mock
    private LlmProviderFactory providerFactory;

    @Mock
    private LlmProvider llmProvider;

    @Mock
    private UserService userService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private DiagnosticSkill diagnosticSkill;

    @InjectMocks
    private AiController aiController;

    private MockMvc mockMvc;

    private final UUID projectId = UUID.randomUUID();
    private final String userEmail = "user@test.com";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(aiController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(userEmail, "", List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));

        lenient().when(providerFactory.getProvider()).thenReturn(llmProvider);
        lenient().when(llmProvider.provider()).thenReturn(AiProvider.MOCK);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private AiDiagnosticResponse mockDiagnosticResponse() {
        return new AiDiagnosticResponse(
                75,
                List.of("Tema bem definido"),
                List.of("Abstract incompleto"),
                List.of("Adicionar mais detalhes no abstract"));
    }

    @Test
    void diagnose_shouldReturn200WithDiagnosticResult() throws Exception {
        when(diagnosticSkill.diagnose(eq(projectId), eq(userEmail)))
                .thenReturn(mockDiagnosticResponse());

        mockMvc.perform(post("/projects/{id}/ai/diagnose", projectId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.score").value(75))
                .andExpect(jsonPath("$.data.strengths[0]").value("Tema bem definido"))
                .andExpect(jsonPath("$.data.gaps[0]").value("Abstract incompleto"))
                .andExpect(jsonPath("$.data.suggestions[0]").value("Adicionar mais detalhes no abstract"));
    }

    @Test
    void diagnose_shouldReturn404WhenProjectNotOwnedByUser() throws Exception {
        when(diagnosticSkill.diagnose(any(), anyString()))
                .thenThrow(new ResourceNotFoundException("Projeto não encontrado"));

        mockMvc.perform(post("/projects/{id}/ai/diagnose", projectId))
                .andExpect(status().isNotFound());
    }

    @Test
    void diagnose_shouldReturn400WhenGateFailsDueToMissingTitleOrTheme() throws Exception {
        when(diagnosticSkill.diagnose(any(), anyString()))
                .thenThrow(new BusinessException("O projeto precisa ter título e tema para o diagnóstico."));

        mockMvc.perform(post("/projects/{id}/ai/diagnose", projectId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("O projeto precisa ter título e tema para o diagnóstico."));
    }

    @Test
    void diagnose_shouldReturn400WhenQuotaExceeded() throws Exception {
        when(diagnosticSkill.diagnose(any(), anyString()))
                .thenThrow(new BusinessException("Limite diário de uso de IA atingido."));

        mockMvc.perform(post("/projects/{id}/ai/diagnose", projectId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Limite diário de uso de IA atingido."));
    }

    @Test
    void diagnose_shouldReturn400WhenNoChaptersExist() throws Exception {
        when(diagnosticSkill.diagnose(any(), anyString()))
                .thenThrow(new BusinessException("O projeto precisa ter pelo menos um capítulo para o diagnóstico."));

        mockMvc.perform(post("/projects/{id}/ai/diagnose", projectId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O projeto precisa ter pelo menos um capítulo para o diagnóstico."));
    }

    @Test
    void getStatus_shouldStillReturn200AfterAddingDiagnoseEndpoint() throws Exception {
        User user = User.builder().id(UUID.randomUUID()).email(userEmail)
                .plan(UserPlan.FREE).role(UserRole.STUDENT).build();
        when(userService.findEntityByEmail(userEmail)).thenReturn(user);
        when(projectRepository.findByIdAndUserId(eq(projectId), eq(user.getId())))
                .thenReturn(Optional.of(br.com.dwcore.acadflow_api.project.domain.Project.builder()
                        .id(projectId).build()));
        when(quotaService.getStatus(user)).thenReturn(new AiQuotaStatusResponse(0, 5, 0, 50, 5, 50));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/projects/{id}/ai/status", projectId))
                .andExpect(status().isOk());
    }
}
