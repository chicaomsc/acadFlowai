package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.controller.AiController;
import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticMetrics;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmProvider;
import br.com.dwcore.acadflow_api.ai.provider.LlmProviderFactory;
import br.com.dwcore.acadflow_api.ai.service.AiQuotaService;
import br.com.dwcore.acadflow_api.ai.skill.ChapterDiagnosticSkill;
import br.com.dwcore.acadflow_api.ai.skill.DiagnosticSkill;
import br.com.dwcore.acadflow_api.project.repository.ProjectRepository;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.shared.exception.GlobalExceptionHandler;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ChapterDiagnosticControllerTest {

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

    @Mock
    private ChapterDiagnosticSkill chapterDiagnosticSkill;

    @InjectMocks
    private AiController aiController;

    private MockMvc mockMvc;
    private final ObjectMapper mapper = new ObjectMapper();

    private final UUID projectId = UUID.randomUUID();
    private final UUID chapterId = UUID.randomUUID();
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

    private ChapterDiagnosticResponse mockResponse() {
        return new ChapterDiagnosticResponse(
                84,
                List.of("Linguagem formal"),
                List.of("Referências insuficientes"),
                List.of("Adicionar citações"),
                new ChapterDiagnosticMetrics(80, 90, 82, 55, 88));
    }

    private String requestBody() throws Exception {
        return mapper.writeValueAsString(new java.util.HashMap<>() {{
            put("chapterId", chapterId.toString());
        }});
    }

    @Test
    void chapterDiagnostic_shouldReturn200WithFullResult() throws Exception {
        when(chapterDiagnosticSkill.diagnose(eq(projectId), eq(chapterId), eq(userEmail)))
                .thenReturn(mockResponse());

        mockMvc.perform(post("/projects/{id}/ai/chapter-diagnostic", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.score").value(84))
                .andExpect(jsonPath("$.data.strengths[0]").value("Linguagem formal"))
                .andExpect(jsonPath("$.data.weaknesses[0]").value("Referências insuficientes"))
                .andExpect(jsonPath("$.data.suggestions[0]").value("Adicionar citações"))
                .andExpect(jsonPath("$.data.metrics.clarity").value(80))
                .andExpect(jsonPath("$.data.metrics.academicLanguage").value(90))
                .andExpect(jsonPath("$.data.metrics.coherence").value(82))
                .andExpect(jsonPath("$.data.metrics.references").value(55))
                .andExpect(jsonPath("$.data.metrics.structure").value(88));
    }

    @Test
    void chapterDiagnostic_shouldReturn404WhenProjectNotFound() throws Exception {
        when(chapterDiagnosticSkill.diagnose(any(), any(), anyString()))
                .thenThrow(new ResourceNotFoundException("Projeto não encontrado"));

        mockMvc.perform(post("/projects/{id}/ai/chapter-diagnostic", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody()))
                .andExpect(status().isNotFound());
    }

    @Test
    void chapterDiagnostic_shouldReturn404WhenChapterNotFound() throws Exception {
        when(chapterDiagnosticSkill.diagnose(any(), any(), anyString()))
                .thenThrow(new ResourceNotFoundException("Capítulo não encontrado"));

        mockMvc.perform(post("/projects/{id}/ai/chapter-diagnostic", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Capítulo não encontrado"));
    }

    @Test
    void chapterDiagnostic_shouldReturn400WhenContentIsEmpty() throws Exception {
        when(chapterDiagnosticSkill.diagnose(any(), any(), anyString()))
                .thenThrow(new BusinessException("O capítulo precisa ter conteúdo para o diagnóstico."));

        mockMvc.perform(post("/projects/{id}/ai/chapter-diagnostic", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O capítulo precisa ter conteúdo para o diagnóstico."));
    }

    @Test
    void chapterDiagnostic_shouldReturn400WhenContentTooShort() throws Exception {
        when(chapterDiagnosticSkill.diagnose(any(), any(), anyString()))
                .thenThrow(new BusinessException(
                        "O capítulo precisa ter pelo menos 100 caracteres para o diagnóstico."));

        mockMvc.perform(post("/projects/{id}/ai/chapter-diagnostic", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "O capítulo precisa ter pelo menos 100 caracteres para o diagnóstico."));
    }

    @Test
    void chapterDiagnostic_shouldReturn400WhenQuotaExceeded() throws Exception {
        when(chapterDiagnosticSkill.diagnose(any(), any(), anyString()))
                .thenThrow(new BusinessException("Limite diário de uso de IA atingido."));

        mockMvc.perform(post("/projects/{id}/ai/chapter-diagnostic", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Limite diário de uso de IA atingido."));
    }
}
