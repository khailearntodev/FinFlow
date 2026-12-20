package com.finflow.core.wealth.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wealth_ai_advices", indexes = {
        @Index(name = "idx_wealth_ai_user_created", columnList = "user_id, created_at")
})
public class AiAdviceRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "health_score", nullable = false)
    private int healthScore;

    @Column(name = "summary", columnDefinition = "TEXT", nullable = false)
    private String summary;

    @Column(name = "strengths_json", columnDefinition = "TEXT")
    private String strengthsJson;

    @Column(name = "risks_json", columnDefinition = "TEXT")
    private String risksJson;

    @Column(name = "action_plan_json", columnDefinition = "TEXT")
    private String actionPlanJson;

    @Column(name = "portfolio_snapshot_json", columnDefinition = "TEXT")
    private String portfolioSnapshotJson;

    @Column(name = "provider_used", length = 30)
    private String providerUsed;

    @Column(name = "model_used", length = 100)
    private String modelUsed;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;
}
