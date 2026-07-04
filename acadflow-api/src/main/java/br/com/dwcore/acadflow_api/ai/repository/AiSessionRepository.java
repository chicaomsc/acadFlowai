package br.com.dwcore.acadflow_api.ai.repository;

import br.com.dwcore.acadflow_api.ai.domain.AiSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiSessionRepository extends JpaRepository<AiSession, UUID> {
}
