package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.controller.AiController;
import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import br.com.dwcore.acadflow_api.ai.dto.AiQuotaStatusResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmProvider;
import br.com.dwcore.acadflow_api.ai.provider.LlmProviderFactory;
import br.com.dwcore.acadflow_api.ai.service.AiQuotaService;
import br.com.dwcore.acadflow_api.ai.skill.DiagnosticSkill;
import br.com.dwcore.acadflow_api.project.repository.ProjectRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AiControllerTest {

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

    private User domainUser(UserPlan plan) {
        return User.builder().id(UUID.randomUUID()).email(userEmail)
                .plan(plan).role(UserRole.STUDENT).build();
    }

    @Test
    void getStatus_shouldReturn200WithQuotaInfoForFreeUser() throws Exception {
        User user = domainUser(UserPlan.FREE);
        when(userService.findEntityByEmail(userEmail)).thenReturn(user);
        when(projectRepository.findByIdAndUserId(eq(projectId), eq(user.getId())))
                .thenReturn(Optional.of(br.com.dwcore.acadflow_api.project.domain.Project.builder()
                        .id(projectId).build()));
        when(quotaService.getStatus(user)).thenReturn(
                new AiQuotaStatusResponse(2, 5, 10, 50, 3, 40));

        mockMvc.perform(get("/projects/{id}/ai/status", projectId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("MOCK"))
                .andExpect(jsonPath("$.data.quota.dailyUsed").value(2))
                .andExpect(jsonPath("$.data.quota.dailyLimit").value(5))
                .andExpect(jsonPath("$.data.quota.monthlyUsed").value(10))
                .andExpect(jsonPath("$.data.quota.monthlyLimit").value(50))
                .andExpect(jsonPath("$.data.quota.remainingToday").value(3))
                .andExpect(jsonPath("$.data.quota.remainingMonth").value(40));
    }

    @Test
    void getStatus_shouldReturn200WithProUserLimits() throws Exception {
        User user = domainUser(UserPlan.PRO);
        when(userService.findEntityByEmail(userEmail)).thenReturn(user);
        when(projectRepository.findByIdAndUserId(eq(projectId), eq(user.getId())))
                .thenReturn(Optional.of(br.com.dwcore.acadflow_api.project.domain.Project.builder()
                        .id(projectId).build()));
        when(quotaService.getStatus(user)).thenReturn(
                new AiQuotaStatusResponse(5, 30, 100, 500, 25, 400));

        mockMvc.perform(get("/projects/{id}/ai/status", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("MOCK"))
                .andExpect(jsonPath("$.data.quota.dailyLimit").value(30))
                .andExpect(jsonPath("$.data.quota.monthlyLimit").value(500));
    }

    @Test
    void getStatus_shouldReturn404WhenProjectNotOwnedByUser() throws Exception {
        User user = domainUser(UserPlan.FREE);
        when(userService.findEntityByEmail(userEmail)).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any())).thenReturn(Optional.empty());

        mockMvc.perform(get("/projects/{id}/ai/status", projectId))
                .andExpect(status().isNotFound());
    }

    @Test
    void getStatus_shouldReturn404ForSoftDeletedProject() throws Exception {
        User user = domainUser(UserPlan.FREE);
        when(userService.findEntityByEmail(userEmail)).thenReturn(user);
        when(projectRepository.findByIdAndUserId(any(), any()))
                .thenThrow(new ResourceNotFoundException("Projeto não encontrado"));

        mockMvc.perform(get("/projects/{id}/ai/status", projectId))
                .andExpect(status().isNotFound());
    }
}
