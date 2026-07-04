package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.*;
import br.com.dwcore.acadflow_api.ai.repository.AiFeedbackRepository;
import br.com.dwcore.acadflow_api.ai.repository.AiSessionRepository;
import br.com.dwcore.acadflow_api.ai.repository.AiSkillLogRepository;
import br.com.dwcore.acadflow_api.ai.service.AiAuditService;
import br.com.dwcore.acadflow_api.project.domain.Project;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.domain.UserPlan;
import br.com.dwcore.acadflow_api.user.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiAuditServiceTest {

    @Mock
    private AiSessionRepository sessionRepository;

    @Mock
    private AiSkillLogRepository skillLogRepository;

    @Mock
    private AiFeedbackRepository feedbackRepository;

    @InjectMocks
    private AiAuditService auditService;

    private User user() {
        return User.builder().id(UUID.randomUUID()).email("u@test.com")
                .plan(UserPlan.FREE).role(UserRole.STUDENT).build();
    }

    private Project project() {
        return Project.builder().id(UUID.randomUUID()).title("TCC").build();
    }

    @Test
    void createSession_shouldPersistSessionWithCorrectSkill() {
        User user = user();
        Project project = project();
        AiSession saved = AiSession.builder().id(UUID.randomUUID())
                .project(project).user(user).skillId(AiSkillId.DIAGNOSTIC).build();
        when(sessionRepository.save(any())).thenReturn(saved);

        AiSession result = auditService.createSession(project, user, AiSkillId.DIAGNOSTIC);

        assertThat(result.getSkillId()).isEqualTo(AiSkillId.DIAGNOSTIC);
        assertThat(result.getProject()).isEqualTo(project);
        assertThat(result.getUser()).isEqualTo(user);
    }

    @Test
    void logSuccess_shouldSaveSkillLogWithSuccessTrueAndCorrectTokens() {
        User user = user();
        AiSession session = AiSession.builder().id(UUID.randomUUID()).user(user)
                .skillId(AiSkillId.TEXT_REVIEW).build();

        auditService.logSuccess(session, AiProvider.MOCK, "mock-v1", 50, 100, 350);

        ArgumentCaptor<AiSkillLog> captor = ArgumentCaptor.forClass(AiSkillLog.class);
        verify(skillLogRepository).save(captor.capture());
        AiSkillLog log = captor.getValue();
        assertThat(log.isSuccess()).isTrue();
        assertThat(log.getProvider()).isEqualTo(AiProvider.MOCK);
        assertThat(log.getModel()).isEqualTo("mock-v1");
        assertThat(log.getInputTokens()).isEqualTo(50);
        assertThat(log.getOutputTokens()).isEqualTo(100);
        assertThat(log.getLatencyMs()).isEqualTo(350);
        assertThat(log.getErrorCode()).isNull();
    }

    @Test
    void logFailure_shouldSaveSkillLogWithSuccessFalseAndErrorCode() {
        User user = user();
        AiSession session = AiSession.builder().id(UUID.randomUUID()).user(user)
                .skillId(AiSkillId.DIAGNOSTIC).build();

        auditService.logFailure(session, AiProvider.MOCK, "mock-v1", "RuntimeException", 120);

        ArgumentCaptor<AiSkillLog> captor = ArgumentCaptor.forClass(AiSkillLog.class);
        verify(skillLogRepository).save(captor.capture());
        AiSkillLog log = captor.getValue();
        assertThat(log.isSuccess()).isFalse();
        assertThat(log.getErrorCode()).isEqualTo("RuntimeException");
        assertThat(log.getLatencyMs()).isEqualTo(120);
    }

    @Test
    void saveFeedback_shouldPersistWithApprovedAndComment() {
        User user = user();
        UUID sessionId = UUID.randomUUID();
        AiSession session = AiSession.builder().id(sessionId).build();
        AiFeedback saved = AiFeedback.builder().id(UUID.randomUUID()).session(session)
                .user(user).approved(true).comment("Muito útil").build();

        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));
        when(feedbackRepository.save(any())).thenReturn(saved);

        AiFeedback result = auditService.saveFeedback(sessionId, user, true, "Muito útil");

        assertThat(result.isApproved()).isTrue();
        assertThat(result.getComment()).isEqualTo("Muito útil");
    }

    @Test
    void saveFeedback_shouldThrowWhenSessionNotFound() {
        User user = user();
        UUID sessionId = UUID.randomUUID();
        when(sessionRepository.findById(sessionId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> auditService.saveFeedback(sessionId, user, false, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
