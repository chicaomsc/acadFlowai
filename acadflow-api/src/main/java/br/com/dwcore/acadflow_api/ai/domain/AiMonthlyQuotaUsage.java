package br.com.dwcore.acadflow_api.ai.domain;

import br.com.dwcore.acadflow_api.user.domain.User;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "ai_monthly_quota_usage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiMonthlyQuotaUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String usageMonth; // yyyy-MM

    @Column(nullable = false)
    private int requestCount;

    @Column(nullable = false)
    private int tokenCount;
}
