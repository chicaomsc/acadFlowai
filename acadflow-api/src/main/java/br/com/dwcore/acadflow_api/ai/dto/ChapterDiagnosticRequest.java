package br.com.dwcore.acadflow_api.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ChapterDiagnosticRequest {
    private UUID chapterId;
}
