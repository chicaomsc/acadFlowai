package br.com.dwcore.acadflow_api.ai.service;

import br.com.dwcore.acadflow_api.ai.domain.AiSession;
import br.com.dwcore.acadflow_api.ai.domain.AiSkillId;
import br.com.dwcore.acadflow_api.ai.provider.LlmProvider;
import br.com.dwcore.acadflow_api.ai.provider.LlmProviderFactory;
import br.com.dwcore.acadflow_api.ai.provider.LlmRequest;
import br.com.dwcore.acadflow_api.ai.provider.LlmResponse;
import br.com.dwcore.acadflow_api.project.domain.Project;
import br.com.dwcore.acadflow_api.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AiGatewayService {

    private static final double DEFAULT_TEMPERATURE = 0.3;

    private final LlmProviderFactory providerFactory;
    private final AiQuotaService quotaService;
    private final AiAuditService auditService;
    private final PromptBuilderService promptBuilderService;

    @Transactional
    public LlmResponse executeRaw(Project project, User user, AiSkillId skillId,
                                  String userMessage, int maxTokens) {
        return execute(project, user, skillId,
                promptBuilderService.buildSystemPrompt(), userMessage, maxTokens, DEFAULT_TEMPERATURE);
    }

    @Transactional
    public LlmResponse executeRaw(Project project, User user, AiSkillId skillId,
                                  String systemPrompt, String userMessage,
                                  int maxTokens, double temperature) {
        return execute(project, user, skillId, systemPrompt, userMessage, maxTokens, temperature);
    }

    private LlmResponse execute(Project project, User user, AiSkillId skillId,
                                String systemPrompt, String userMessage,
                                int maxTokens, double temperature) {
        quotaService.assertCanUse(user);

        LlmProvider provider = providerFactory.getProvider();
        AiSession session = auditService.createSession(project, user, skillId);

        LlmRequest request = new LlmRequest(systemPrompt, userMessage, maxTokens, temperature);

        long start = System.currentTimeMillis();
        try {
            LlmResponse response = provider.complete(request);
            int latency = (int) (System.currentTimeMillis() - start);
            auditService.logSuccess(session, provider.provider(), provider.modelName(),
                    response.inputTokens(), response.outputTokens(), latency);
            quotaService.incrementUsage(user, response.inputTokens() + response.outputTokens());
            return response;
        } catch (Exception e) {
            int latency = (int) (System.currentTimeMillis() - start);
            auditService.logFailure(session, provider.provider(), provider.modelName(),
                    e.getClass().getSimpleName(), latency);
            throw e;
        }
    }
}
