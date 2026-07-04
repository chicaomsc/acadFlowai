package br.com.dwcore.acadflow_api.ai.service;

import br.com.dwcore.acadflow_api.ai.domain.AiMonthlyQuotaUsage;
import br.com.dwcore.acadflow_api.ai.domain.AiQuotaUsage;
import br.com.dwcore.acadflow_api.ai.dto.AiQuotaStatusResponse;
import br.com.dwcore.acadflow_api.ai.repository.AiMonthlyQuotaUsageRepository;
import br.com.dwcore.acadflow_api.ai.repository.AiQuotaUsageRepository;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.domain.UserPlan;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiQuotaService {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    @Value("${app.ai.quota.free-daily:5}")
    private int freeDailyLimit;

    @Value("${app.ai.quota.free-monthly:50}")
    private int freeMonthlyLimit;

    @Value("${app.ai.quota.pro-daily:30}")
    private int proDailyLimit;

    @Value("${app.ai.quota.pro-monthly:500}")
    private int proMonthlyLimit;

    private final AiQuotaUsageRepository dailyRepo;
    private final AiMonthlyQuotaUsageRepository monthlyRepo;

    public AiQuotaStatusResponse getStatus(User user) {
        LocalDate today = LocalDate.now();
        String usageMonth = today.format(MONTH_FORMAT);

        int dailyUsed = getDailyUsage(user.getId(), today);
        int monthlyUsed = getMonthlyUsage(user.getId(), usageMonth);

        int dailyLimit = user.getPlan() == UserPlan.PRO ? proDailyLimit : freeDailyLimit;
        int monthlyLimit = user.getPlan() == UserPlan.PRO ? proMonthlyLimit : freeMonthlyLimit;

        return new AiQuotaStatusResponse(
                dailyUsed, dailyLimit,
                monthlyUsed, monthlyLimit,
                Math.max(0, dailyLimit - dailyUsed),
                Math.max(0, monthlyLimit - monthlyUsed));
    }

    public void assertCanUse(User user) {
        AiQuotaStatusResponse status = getStatus(user);
        if (status.dailyUsed() >= status.dailyLimit()) {
            throw new BusinessException("Limite diário de uso de IA atingido.");
        }
        if (status.monthlyUsed() >= status.monthlyLimit()) {
            throw new BusinessException("Limite mensal de uso de IA atingido.");
        }
    }

    @Transactional
    public void incrementUsage(User user, int tokens) {
        LocalDate today = LocalDate.now();
        String usageMonth = today.format(MONTH_FORMAT);

        AiQuotaUsage daily = dailyRepo.findByUserIdAndUsageDate(user.getId(), today)
                .orElse(AiQuotaUsage.builder().user(user).usageDate(today).requestCount(0).tokenCount(0).build());
        daily.setRequestCount(daily.getRequestCount() + 1);
        daily.setTokenCount(daily.getTokenCount() + tokens);
        dailyRepo.save(daily);

        AiMonthlyQuotaUsage monthly = monthlyRepo.findByUserIdAndUsageMonth(user.getId(), usageMonth)
                .orElse(AiMonthlyQuotaUsage.builder().user(user).usageMonth(usageMonth).requestCount(0).tokenCount(0).build());
        monthly.setRequestCount(monthly.getRequestCount() + 1);
        monthly.setTokenCount(monthly.getTokenCount() + tokens);
        monthlyRepo.save(monthly);
    }

    private int getDailyUsage(UUID userId, LocalDate date) {
        return dailyRepo.findByUserIdAndUsageDate(userId, date)
                .map(AiQuotaUsage::getRequestCount)
                .orElse(0);
    }

    private int getMonthlyUsage(UUID userId, String usageMonth) {
        return monthlyRepo.findByUserIdAndUsageMonth(userId, usageMonth)
                .map(AiMonthlyQuotaUsage::getRequestCount)
                .orElse(0);
    }
}
