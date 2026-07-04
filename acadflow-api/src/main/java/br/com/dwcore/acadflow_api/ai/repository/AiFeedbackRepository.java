package br.com.dwcore.acadflow_api.ai.repository;

import br.com.dwcore.acadflow_api.ai.domain.AiFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiFeedbackRepository extends JpaRepository<AiFeedback, UUID> {
}
