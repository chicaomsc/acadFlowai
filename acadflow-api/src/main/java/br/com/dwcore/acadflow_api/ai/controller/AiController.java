package br.com.dwcore.acadflow_api.ai.controller;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;
import br.com.dwcore.acadflow_api.ai.dto.AiDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.dto.AiQuotaStatusResponse;
import br.com.dwcore.acadflow_api.ai.dto.AiStatusResponse;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticRequest;
import br.com.dwcore.acadflow_api.ai.dto.ChapterDiagnosticResponse;
import br.com.dwcore.acadflow_api.ai.provider.LlmProviderFactory;
import br.com.dwcore.acadflow_api.ai.service.AiQuotaService;
import br.com.dwcore.acadflow_api.ai.skill.ChapterDiagnosticSkill;
import br.com.dwcore.acadflow_api.ai.skill.DiagnosticSkill;
import br.com.dwcore.acadflow_api.project.repository.ProjectRepository;
import br.com.dwcore.acadflow_api.shared.exception.ResourceNotFoundException;
import br.com.dwcore.acadflow_api.shared.response.ApiResponse;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/projects/{projectId}/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiQuotaService quotaService;
    private final LlmProviderFactory providerFactory;
    private final UserService userService;
    private final ProjectRepository projectRepository;
    private final DiagnosticSkill diagnosticSkill;
    private final ChapterDiagnosticSkill chapterDiagnosticSkill;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<AiStatusResponse>> getStatus(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findEntityByEmail(userDetails.getUsername());
        projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Projeto não encontrado"));
        AiQuotaStatusResponse quota = quotaService.getStatus(user);
        AiProvider provider = providerFactory.getProvider().provider();
        return ResponseEntity.ok(ApiResponse.success(new AiStatusResponse(provider, quota)));
    }

    @PostMapping("/diagnose")
    public ResponseEntity<ApiResponse<AiDiagnosticResponse>> diagnose(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserDetails userDetails) {
        AiDiagnosticResponse result = diagnosticSkill.diagnose(projectId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/chapter-diagnostic")
    public ResponseEntity<ApiResponse<ChapterDiagnosticResponse>> chapterDiagnostic(
            @PathVariable UUID projectId,
            @RequestBody ChapterDiagnosticRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        ChapterDiagnosticResponse result = chapterDiagnosticSkill.diagnose(
                projectId, request.getChapterId(), userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
