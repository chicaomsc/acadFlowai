package br.com.dwcore.acadflow_api.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SelectionSuggestionRequest {
    private String selectedText;
    private String selectionContextBefore;
    private String selectionContextAfter;
}
