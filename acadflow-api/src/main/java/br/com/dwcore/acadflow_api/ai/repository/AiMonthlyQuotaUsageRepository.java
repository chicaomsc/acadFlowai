package br.com.dwcore.acadflow_api.ai.repository;

import br.com.dwcore.acadflow_api.ai.domain.AiMonthlyQuotaUsage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AiMonthlyQuotaUsageRepository extends JpaRepository<AiMonthlyQuotaUsage, UUID> {

    Optional<AiMonthlyQuotaUsage> findByUserIdAndUsageMonth(UUID userId, String usageMonth);
}
