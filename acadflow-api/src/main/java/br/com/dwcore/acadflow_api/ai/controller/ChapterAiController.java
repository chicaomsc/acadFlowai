package br.com.dwcore.acadflow_api.ai.controller;

import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionRequest;
import br.com.dwcore.acadflow_api.ai.dto.SelectionSuggestionResponse;
import br.com.dwcore.acadflow_api.ai.skill.SelectionSuggestionSkill;
import br.com.dwcore.acadflow_api.shared.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/projects/{projectId}/chapters/{chapterId}/ai")
@RequiredArgsConstructor
public class ChapterAiController {

    private final SelectionSuggestionSkill selectionSuggestionSkill;

    @PostMapping("/suggest-selection")
    public ResponseEntity<ApiResponse<SelectionSuggestionResponse>> suggestSelection(
            @PathVariable UUID projectId,
            @PathVariable UUID chapterId,
            @RequestBody SelectionSuggestionRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        SelectionSuggestionResponse result = selectionSuggestionSkill.suggest(
                projectId, chapterId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
