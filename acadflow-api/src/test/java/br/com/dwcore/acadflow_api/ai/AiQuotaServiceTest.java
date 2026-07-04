package br.com.dwcore.acadflow_api.ai;

import br.com.dwcore.acadflow_api.ai.domain.AiMonthlyQuotaUsage;
import br.com.dwcore.acadflow_api.ai.domain.AiQuotaUsage;
import br.com.dwcore.acadflow_api.ai.dto.AiQuotaStatusResponse;
import br.com.dwcore.acadflow_api.ai.repository.AiMonthlyQuotaUsageRepository;
import br.com.dwcore.acadflow_api.ai.repository.AiQuotaUsageRepository;
import br.com.dwcore.acadflow_api.ai.service.AiQuotaService;
import br.com.dwcore.acadflow_api.shared.exception.BusinessException;
import br.com.dwcore.acadflow_api.user.domain.User;
import br.com.dwcore.acadflow_api.user.domain.UserPlan;
import br.com.dwcore.acadflow_api.user.domain.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiQuotaServiceTest {

    @Mock
    private AiQuotaUsageRepository dailyRepo;

    @Mock
    private AiMonthlyQuotaUsageRepository monthlyRepo;

    @InjectMocks
    private AiQuotaService quotaService;

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(quotaService, "freeDailyLimit", 5);
        ReflectionTestUtils.setField(quotaService, "freeMonthlyLimit", 50);
        ReflectionTestUtils.setField(quotaService, "proDailyLimit", 30);
        ReflectionTestUtils.setField(quotaService, "proMonthlyLimit", 500);
    }

    private User freeUser() {
        return User.builder().id(UUID.randomUUID()).email("free@test.com").plan(UserPlan.FREE).role(UserRole.STUDENT).build();
    }

    private User proUser() {
        return User.builder().id(UUID.randomUUID()).email("pro@test.com").plan(UserPlan.PRO).role(UserRole.STUDENT).build();
    }

    @Test
    void getStatus_shouldReturnFreeUserLimitsWithRemainingFields() {
        User user = freeUser();
        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.empty());
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.empty());

        AiQuotaStatusResponse status = quotaService.getStatus(user);

        assertThat(status.dailyLimit()).isEqualTo(5);
        assertThat(status.monthlyLimit()).isEqualTo(50);
        assertThat(status.dailyUsed()).isZero();
        assertThat(status.monthlyUsed()).isZero();
        assertThat(status.remainingToday()).isEqualTo(5);
        assertThat(status.remainingMonth()).isEqualTo(50);
    }

    @Test
    void getStatus_shouldReturnProUserLimits() {
        User user = proUser();
        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.empty());
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.empty());

        AiQuotaStatusResponse status = quotaService.getStatus(user);

        assertThat(status.dailyLimit()).isEqualTo(30);
        assertThat(status.monthlyLimit()).isEqualTo(500);
        assertThat(status.remainingToday()).isEqualTo(30);
        assertThat(status.remainingMonth()).isEqualTo(500);
    }

    @Test
    void getStatus_shouldReflectExistingUsageAndDecreaseRemaining() {
        User user = freeUser();
        String usageMonth = LocalDate.now().format(MONTH_FORMAT);
        AiQuotaUsage daily = AiQuotaUsage.builder().user(user).usageDate(LocalDate.now())
                .requestCount(3).tokenCount(1000).build();
        AiMonthlyQuotaUsage monthly = AiMonthlyQuotaUsage.builder().user(user)
                .usageMonth(usageMonth).requestCount(10).tokenCount(5000).build();

        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.of(daily));
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.of(monthly));

        AiQuotaStatusResponse status = quotaService.getStatus(user);

        assertThat(status.dailyUsed()).isEqualTo(3);
        assertThat(status.monthlyUsed()).isEqualTo(10);
        assertThat(status.remainingToday()).isEqualTo(2);
        assertThat(status.remainingMonth()).isEqualTo(40);
    }

    @Test
    void getStatus_shouldClampRemainingToZeroWhenLimitExceeded() {
        User user = freeUser();
        AiQuotaUsage daily = AiQuotaUsage.builder().user(user).usageDate(LocalDate.now())
                .requestCount(6).tokenCount(0).build();
        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.of(daily));
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.empty());

        AiQuotaStatusResponse status = quotaService.getStatus(user);

        assertThat(status.remainingToday()).isZero();
    }

    @Test
    void assertCanUse_shouldPassWhenUnderBothLimits() {
        User user = freeUser();
        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.empty());
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.empty());

        quotaService.assertCanUse(user);
    }

    @Test
    void assertCanUse_shouldThrowWhenDailyLimitReached() {
        User user = freeUser();
        AiQuotaUsage daily = AiQuotaUsage.builder().user(user).usageDate(LocalDate.now())
                .requestCount(5).tokenCount(0).build();
        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.of(daily));
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> quotaService.assertCanUse(user))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("diário");
    }

    @Test
    void assertCanUse_shouldThrowWhenMonthlyLimitReached() {
        User user = freeUser();
        AiQuotaUsage daily = AiQuotaUsage.builder().user(user).usageDate(LocalDate.now())
                .requestCount(0).tokenCount(0).build();
        String usageMonth = LocalDate.now().format(MONTH_FORMAT);
        AiMonthlyQuotaUsage monthly = AiMonthlyQuotaUsage.builder().user(user)
                .usageMonth(usageMonth).requestCount(50).tokenCount(0).build();

        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.of(daily));
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.of(monthly));

        assertThatThrownBy(() -> quotaService.assertCanUse(user))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("mensal");
    }

    @Test
    void incrementUsage_shouldCreateNewRecordsWhenNoneExist() {
        User user = freeUser();
        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.empty());
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.empty());

        quotaService.incrementUsage(user, 100);

        verify(dailyRepo).save(argThat(d -> d.getRequestCount() == 1 && d.getTokenCount() == 100));
        verify(monthlyRepo).save(argThat(m -> m.getRequestCount() == 1 && m.getTokenCount() == 100));
    }

    @Test
    void incrementUsage_shouldUpdateExistingRecords() {
        User user = freeUser();
        String usageMonth = LocalDate.now().format(MONTH_FORMAT);
        AiQuotaUsage existing = AiQuotaUsage.builder().user(user).usageDate(LocalDate.now())
                .requestCount(2).tokenCount(200).build();
        AiMonthlyQuotaUsage existingMonthly = AiMonthlyQuotaUsage.builder().user(user)
                .usageMonth(usageMonth).requestCount(5).tokenCount(500).build();

        when(dailyRepo.findByUserIdAndUsageDate(eq(user.getId()), any())).thenReturn(Optional.of(existing));
        when(monthlyRepo.findByUserIdAndUsageMonth(eq(user.getId()), anyString())).thenReturn(Optional.of(existingMonthly));

        quotaService.incrementUsage(user, 50);

        verify(dailyRepo).save(argThat(d -> d.getRequestCount() == 3 && d.getTokenCount() == 250));
        verify(monthlyRepo).save(argThat(m -> m.getRequestCount() == 6 && m.getTokenCount() == 550));
    }
}
