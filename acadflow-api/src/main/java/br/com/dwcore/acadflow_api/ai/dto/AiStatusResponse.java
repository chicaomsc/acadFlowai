package br.com.dwcore.acadflow_api.ai.dto;

import br.com.dwcore.acadflow_api.ai.domain.AiProvider;

public record AiStatusResponse(AiProvider provider, AiQuotaStatusResponse quota) {
}
