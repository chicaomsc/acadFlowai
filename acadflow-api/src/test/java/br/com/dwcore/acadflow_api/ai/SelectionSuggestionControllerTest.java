package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.controller.ChapterAiController;
import br.com.dwcore.acadflow_api.ai.dto.SelectionIssue;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionResponse;
import br.com.dwcore.acadflow_api.ai.skill.SelectionSuggestionSkill;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.shared.exception.GlobalExceptionHandler;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SelectionSuggestionControllerTest {

    @Mock
    private SelectionSuggestionSkill selectionSuggestionSkill;

    @InjectMocks
    private ChapterAiController controller;

    private MockMvc mockMvc;
    private final ObjectMapper mapper = new ObjectMapper();

    private final UUID projectId = UUID.randomUUID();
    private final UUID chapterId = UUID.randomUUID();
    private final String userEmail = "user@test.com";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(userEmail, "", List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private SelectionSuggestionResponse mockResponse() {
        return new SelectionSuggestionResponse(
                List.of(new SelectionIssue(
                        SelectionIssue.Type.CLARITY,
                        SelectionIssue.Severity.MEDIUM,
                        "Frase extensa",
                        "Divida em frases menores")),
                "O trecho apresenta clareza moderada.");
    }

    private String requestBody(String selectedText) throws Exception {
        return mapper.writeValueAsString(new java.util.HashMap<>() {{
            put("selectedText", selectedText);
        }});
    }

    private String validSelectedText() {
        return "A utilização de modelos de linguagem no contexto acadêmico levanta questões éticas.";
    }

    @Test
    void suggestSelection_shouldReturn200WithFullResult() throws Exception {
        when(selectionSuggestionSkill.suggest(eq(projectId), eq(chapterId), any(), eq(userEmail)))
                .thenReturn(mockResponse());

        mockMvc.perform(post("/projects/{pId}/chapters/{cId}/ai/suggest-selection",
                        projectId, chapterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(validSelectedText())))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.issues[0].type").value("CLARITY"))
                .andExpect(jsonPath("$.data.issues[0].severity").value("MEDIUM"))
                .andExpect(jsonPath("$.data.issues[0].comment").value("Frase extensa"))
                .andExpect(jsonPath("$.data.issues[0].suggestion").value("Divida em frases menores"))
                .andExpect(jsonPath("$.data.summary").value("O trecho apresenta clareza moderada."));
    }

    @Test
    void suggestSelection_shouldReturn404WhenProjectNotFound() throws Exception {
        when(selectionSuggestionSkill.suggest(any(), any(), any(), anyString()))
                .thenThrow(new ResourceNotFoundException("Projeto não encontrado"));

        mockMvc.perform(post("/projects/{pId}/chapters/{cId}/ai/suggest-selection",
                        projectId, chapterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(validSelectedText())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Projeto não encontrado"));
    }

    @Test
    void suggestSelection_shouldReturn404WhenChapterNotFound() throws Exception {
        when(selectionSuggestionSkill.suggest(any(), any(), any(), anyString()))
                .thenThrow(new ResourceNotFoundException("Capítulo não encontrado"));

        mockMvc.perform(post("/projects/{pId}/chapters/{cId}/ai/suggest-selection",
                        projectId, chapterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(validSelectedText())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Capítulo não encontrado"));
    }

    @Test
    void suggestSelection_shouldReturn400WhenSelectedTextTooShort() throws Exception {
        when(selectionSuggestionSkill.suggest(any(), any(), any(), anyString()))
                .thenThrow(new BusinessException(
                        "O trecho selecionado precisa ter pelo menos 40 caracteres."));

        mockMvc.perform(post("/projects/{pId}/chapters/{cId}/ai/suggest-selection",
                        projectId, chapterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("Curto.")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "O trecho selecionado precisa ter pelo menos 40 caracteres."));
    }

    @Test
    void suggestSelection_shouldReturn400WhenSelectedTextTooLong() throws Exception {
        when(selectionSuggestionSkill.suggest(any(), any(), any(), anyString()))
                .thenThrow(new BusinessException(
                        "O trecho selecionado não pode ter mais de 2000 caracteres."));

        mockMvc.perform(post("/projects/{pId}/chapters/{cId}/ai/suggest-selection",
                        projectId, chapterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(validSelectedText())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "O trecho selecionado não pode ter mais de 2000 caracteres."));
    }

    @Test
    void suggestSelection_shouldReturn400WhenQuotaExceeded() throws Exception {
        when(selectionSuggestionSkill.suggest(any(), any(), any(), anyString()))
                .thenThrow(new BusinessException("Limite diário de uso de IA atingido."));

        mockMvc.perform(post("/projects/{pId}/chapters/{cId}/ai/suggest-selection",
                        projectId, chapterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(validSelectedText())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Limite diário de uso de IA atingido."));
    }
}
