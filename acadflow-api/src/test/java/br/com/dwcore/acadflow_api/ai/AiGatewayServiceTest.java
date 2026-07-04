package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import br.com.dwcore.acadflow_api.ai.domain.AiSession;
import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.provider.*;
import br.com.dwcore.acadflow_api.ai.service.AiAuditService;
import br.com.dwcore.acadflow_api.ai.service.AiGatewayService;
import br.com.dwcore.acadflow_api.ai.service.AiQuotaService;
import br.com.dwcore.acadflow_api.ai.service.PromptBuilderService;
import br.com.dwcore.acadflow_api.project.domain.Project;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.domain.UserPlan;
import br.com.dwcore.acadflow_api.user.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiGatewayServiceTest {

    @Mock
    private LlmProviderFactory providerFactory;

    @Mock
    private AiQuotaService quotaService;

    @Mock
    private AiAuditService auditService;

    @Mock
    private PromptBuilderService promptBuilderService;

    @InjectMocks
    private AiGatewayService gatewayService;

    private User user() {
        return User.builder().id(UUID.randomUUID()).email("u@test.com")
                .plan(UserPlan.FREE).role(UserRole.STUDENT).build();
    }

    private Project project() {
        return Project.builder().id(UUID.randomUUID()).title("TCC").build();
    }

    private AiSession session(User user, Project project) {
        return AiSession.builder().id(UUID.randomUUID()).user(user).project(project)
                .skillId(AiSkillId.DIAGNOSTIC).build();
    }

    @Test
    void executeRaw_shouldReturnResponseOnSuccess() {
        User user = user();
        Project project = project();
        AiSession session = session(user, project);
        LlmProvider provider = mock(LlmProvider.class);
        LlmResponse response = new LlmResponse("Diagnóstico completo.", 20, 80, "mock-v1");

        when(providerFactory.getProvider()).thenReturn(provider);
        when(provider.provider()).thenReturn(AiProvider.MOCK);
        when(provider.modelName()).thenReturn("mock-v1");
        when(auditService.createSession(any(), any(), any())).thenReturn(session);
        when(promptBuilderService.buildSystemPrompt()).thenReturn("system");
        when(provider.complete(any())).thenReturn(response);

        LlmResponse result = gatewayService.executeRaw(project, user, AiSkillId.DIAGNOSTIC, "Analise meu TCC", 500);

        assertThat(result.content()).isEqualTo("Diagnóstico completo.");
        assertThat(result.modelUsed()).isEqualTo("mock-v1");
    }

    @Test
    void executeRaw_shouldCallAuditSuccessAndIncrementQuota() {
        User user = user();
        Project project = project();
        AiSession session = session(user, project);
        LlmProvider provider = mock(LlmProvider.class);
        LlmResponse response = new LlmResponse("ok", 10, 40, "mock-v1");

        when(providerFactory.getProvider()).thenReturn(provider);
        when(provider.provider()).thenReturn(AiProvider.MOCK);
        when(provider.modelName()).thenReturn("mock-v1");
        when(auditService.createSession(any(), any(), any())).thenReturn(session);
        when(promptBuilderService.buildSystemPrompt()).thenReturn("system");
        when(provider.complete(any())).thenReturn(response);

        gatewayService.executeRaw(project, user, AiSkillId.TEXT_REVIEW, "msg", 200);

        verify(auditService).logSuccess(eq(session), eq(AiProvider.MOCK), eq("mock-v1"),
                eq(10), eq(40), anyInt());
        verify(quotaService).incrementUsage(eq(user), eq(50));
    }

    @Test
    void executeRaw_shouldCallAuditFailureOnProviderException() {
        User user = user();
        Project project = project();
        AiSession session = session(user, project);
        LlmProvider provider = mock(LlmProvider.class);

        when(providerFactory.getProvider()).thenReturn(provider);
        when(provider.provider()).thenReturn(AiProvider.MOCK);
        when(provider.modelName()).thenReturn("mock-v1");
        when(auditService.createSession(any(), any(), any())).thenReturn(session);
        when(promptBuilderService.buildSystemPrompt()).thenReturn("system");
        when(provider.complete(any())).thenThrow(new RuntimeException("provider error"));

        assertThatThrownBy(() ->
                gatewayService.executeRaw(project, user, AiSkillId.DIAGNOSTIC, "msg", 200))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("provider error");

        verify(auditService).logFailure(eq(session), eq(AiProvider.MOCK), eq("mock-v1"),
                eq("RuntimeException"), anyInt());
        verify(quotaService, never()).incrementUsage(any(), anyInt());
    }

    @Test
    void executeRaw_shouldThrowAndSkipAuditWhenQuotaExceeded() {
        User user = user();
        Project project = project();
        doThrow(new BusinessException("Limite diário de uso de IA atingido."))
                .when(quotaService).assertCanUse(user);

        assertThatThrownBy(() ->
                gatewayService.executeRaw(project, user, AiSkillId.DIAGNOSTIC, "msg", 200))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("diário");

        verify(providerFactory, never()).getProvider();
        verify(auditService, never()).createSession(any(), any(), any());
    }

    @Test
    void executeRaw_shouldPassTemperatureInRequest() {
        User user = user();
        Project project = project();
        AiSession session = session(user, project);
        LlmProvider provider = mock(LlmProvider.class);
        LlmResponse response = new LlmResponse("ok", 5, 10, "mock-v1");

        when(providerFactory.getProvider()).thenReturn(provider);
        when(provider.provider()).thenReturn(AiProvider.MOCK);
        when(provider.modelName()).thenReturn("mock-v1");
        when(auditService.createSession(any(), any(), any())).thenReturn(session);
        when(promptBuilderService.buildSystemPrompt()).thenReturn("sys");
        when(provider.complete(any())).thenReturn(response);

        gatewayService.executeRaw(project, user, AiSkillId.DIAGNOSTIC, "msg", 300);

        verify(provider).complete(argThat(req -> req.temperature() == 0.3 && req.maxTokens() == 300));
    }

    @Test
    void executeRaw_withCustomSystemPromptAndTemperature_shouldPassBothToProvider() {
        User user = user();
        Project project = project();
        AiSession session = session(user, project);
        LlmProvider provider = mock(LlmProvider.class);
        LlmResponse response = new LlmResponse("ok", 5, 10, "mock-v1");

        when(providerFactory.getProvider()).thenReturn(provider);
        when(provider.provider()).thenReturn(AiProvider.MOCK);
        when(provider.modelName()).thenReturn("mock-v1");
        when(auditService.createSession(any(), any(), any())).thenReturn(session);
        when(provider.complete(any())).thenReturn(response);

        gatewayService.executeRaw(project, user, AiSkillId.CHAPTER_DIAGNOSTIC,
                "custom system prompt", "user msg", 1000, 0.2);

        verify(provider).complete(argThat(req ->
                req.temperature() == 0.2
                        && req.maxTokens() == 1000
                        && req.systemPrompt().equals("custom system prompt")
                        && req.userMessage().equals("user msg")));
        verify(promptBuilderService, never()).buildSystemPrompt();
    }

    @Test
    void executeRaw_withCustomParams_shouldCallAuditSuccessAndIncrementQuota() {
        User user = user();
        Project project = project();
        AiSession session = session(user, project);
        LlmProvider provider = mock(LlmProvider.class);
        LlmResponse response = new LlmResponse("ok", 15, 60, "mock-v1");

        when(providerFactory.getProvider()).thenReturn(provider);
        when(provider.provider()).thenReturn(AiProvider.MOCK);
        when(provider.modelName()).thenReturn("mock-v1");
        when(auditService.createSession(any(), any(), any())).thenReturn(session);
        when(provider.complete(any())).thenReturn(response);

        gatewayService.executeRaw(project, user, AiSkillId.CHAPTER_DIAGNOSTIC,
                "sys", "msg", 1000, 0.2);

        verify(auditService).logSuccess(eq(session), eq(AiProvider.MOCK), eq("mock-v1"),
                eq(15), eq(60), anyInt());
        verify(quotaService).incrementUsage(eq(user), eq(75));
    }
}
