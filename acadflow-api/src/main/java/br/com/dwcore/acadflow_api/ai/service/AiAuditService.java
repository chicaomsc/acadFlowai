package br.com.dwcore.acadflow_api.ai.service;

import br.com.dwcore.acadflow_api.ai.domain.*;
import br.com.dwcore.acadflow_api.ai.repository.AiFeedbackRepository;
import br.com.dwcore.acadflow_api.ai.repository.AiSessionRepository;
import br.com.dwcore.acadflow_api.ai.repository.AiSkillLogRepository;
import br.com.dwcore.acadflow_api.project.domain.Project;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiAuditService {

    private final AiSessionRepository sessionRepository;
    private final AiSkillLogRepository skillLogRepository;
    private final AiFeedbackRepository feedbackRepository;

    @Transactional
    public AiSession createSession(Project project, User user, AiSkillId skillId) {
        AiSession session = AiSession.builder()
                .project(project)
                .user(user)
                .skillId(skillId)
                .build();
        return sessionRepository.save(session);
    }

    @Transactional
    public void logSuccess(AiSession session, AiProvider provider, String model,
                           int inputTokens, int outputTokens, int latencyMs) {
        AiSkillLog log = AiSkillLog.builder()
                .session(session)
                .provider(provider)
                .model(model)
                .inputTokens(inputTokens)
                .outputTokens(outputTokens)
                .latencyMs(latencyMs)
                .success(true)
                .build();
        skillLogRepository.save(log);
    }

    @Transactional
    public void logFailure(AiSession session, AiProvider provider, String model,
                           String errorCode, int latencyMs) {
        AiSkillLog log = AiSkillLog.builder()
                .session(session)
                .provider(provider)
                .model(model)
                .inputTokens(0)
                .outputTokens(0)
                .latencyMs(latencyMs)
                .success(false)
                .errorCode(errorCode)
                .build();
        skillLogRepository.save(log);
    }

    @Transactional
    public AiFeedback saveFeedback(UUID sessionId, User user, boolean approved, String comment) {
        AiSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Sessão de IA não encontrada"));
        AiFeedback feedback = AiFeedback.builder()
                .session(session)
                .user(user)
                .approved(approved)
                .comment(comment)
                .build();
        return feedbackRepository.save(feedback);
    }
}
