package br.com.dwcore.acadflow_api.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SelectionIssue {

    public enum Type {
        CLARITY, COHERENCE, ACADEMIC_TONE, GRAMMAR, STRUCTURE
    }

    public enum Severity {
        LOW, MEDIUM, HIGH
    }

    private Type type;
    private Severity severity;
    private String comment;
    private String suggestion;
}
