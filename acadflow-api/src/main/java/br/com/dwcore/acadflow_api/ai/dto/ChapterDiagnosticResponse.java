package br.com.dwcore.acadflow_api.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChapterDiagnosticResponse {
    private int score;
    private List<String> strengths;
    private List<String> weaknesses;
    private List<String> suggestions;
    private ChapterDiagnosticMetrics metrics;
}
