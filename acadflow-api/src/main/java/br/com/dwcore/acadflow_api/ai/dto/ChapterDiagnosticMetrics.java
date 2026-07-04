package br.com.dwcore.acadflow_api.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChapterDiagnosticMetrics {
    private int clarity;
    private int academicLanguage;
    private int coherence;
    private int references;
    private int structure;
}
