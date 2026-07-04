package br.com.dwcore.acadflow_api.ai.repository;

import br.com.dwcore.acadflow_api.ai.domain.AiQuotaUsage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface AiQuotaUsageRepository extends JpaRepository<AiQuotaUsage, UUID> {

    Optional<AiQuotaUsage> findByUserIdAndUsageDate(UUID userId, LocalDate usageDate);
}
