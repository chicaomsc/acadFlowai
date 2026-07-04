package br.com.dwcore.acadflow_api.ai.dto;

public record AiQuotaStatusResponse(
        int dailyUsed,
        int dailyLimit,
        int monthlyUsed,
        int monthlyLimit,
        int remainingToday,
        int remainingMonth
) {
}
