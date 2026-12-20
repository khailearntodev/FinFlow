package com.finflow.core.wealth.domain;

import com.finflow.core.wealth.enums.MascotProfileType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wealth_risk_profiles", uniqueConstraints = {
        @UniqueConstraint(name = "uk_wealth_risk_profile_user", columnNames = {"user_id"})
})
public class WealthRiskProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "mascot_type", nullable = false, length = 30)
    private MascotProfileType mascotType;

    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson;

    @Column(name = "target_allocation_json", columnDefinition = "TEXT")
    private String targetAllocationJson;

    @Column(name = "monthly_expense_baseline", precision = 15, scale = 2)
    private BigDecimal monthlyExpenseBaseline;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private ZonedDateTime updatedAt;
}
