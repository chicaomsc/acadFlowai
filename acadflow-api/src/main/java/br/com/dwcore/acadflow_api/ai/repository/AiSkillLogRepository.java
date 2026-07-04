package br.com.dwcore.acadflow_api.ai.repository;

import br.com.dwcore.acadflow_api.ai.domain.AiSkillLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiSkillLogRepository extends JpaRepository<AiSkillLog, UUID> {
}
