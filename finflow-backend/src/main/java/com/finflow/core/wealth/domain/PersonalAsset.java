package com.finflow.core.wealth.domain;

import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.enums.LiquidityLevel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wealth_assets", indexes = {
        @Index(name = "idx_wealth_assets_user", columnList = "user_id")
})
public class PersonalAsset {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", nullable = false, length = 30)
    private AssetType assetType;

    @Column(name = "institution", length = 100)
    private String institution;

    @Column(name = "symbol", length = 20)
    private String symbol;

    @Column(name = "quantity", nullable = false, precision = 20, scale = 4)
    private BigDecimal quantity;

    @Column(name = "unit", length = 20)
    private String unit;

    @Column(name = "unit_price", precision = 20, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "price_updated_at")
    private ZonedDateTime priceUpdatedAt;

    @Column(name = "cost_basis", nullable = false, precision = 18, scale = 2)
    private BigDecimal costBasis;

    @Column(name = "current_value", nullable = false, precision = 18, scale = 2)
    private BigDecimal currentValue;

    @Column(name = "annual_interest_rate", precision = 7, scale = 3)
    private BigDecimal annualInterestRate;

    @Column(name = "expected_return_rate", precision = 7, scale = 3)
    private BigDecimal expectedReturnRate;

    @Column(name = "monthly_contribution", precision = 15, scale = 2)
    private BigDecimal monthlyContribution;

    @Enumerated(EnumType.STRING)
    @Column(name = "liquidity_level", nullable = false, length = 10)
    private LiquidityLevel liquidityLevel;

    @Column(name = "term_months")
    private Integer termMonths;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "maturity_date")
    private LocalDate maturityDate;

    @Column(name = "maturity_reminder_sent_for_date")
    private LocalDate maturityReminderSentForDate;

    @Builder.Default
    @Column(name = "auto_renew", nullable = false)
    private boolean autoRenew = false;

    @Column(name = "notes", length = 500)
    private String notes;

    @Builder.Default
    @Column(name = "archived", nullable = false)
    private boolean archived = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private ZonedDateTime updatedAt;
}
