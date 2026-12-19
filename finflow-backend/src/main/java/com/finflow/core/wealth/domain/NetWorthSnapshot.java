package com.finflow.core.wealth.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wealth_net_worth_snapshots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_wealth_snapshot_user_month",
                columnNames = {"user_id", "snapshot_year", "snapshot_month"})
})
public class NetWorthSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "snapshot_year", nullable = false)
    private Integer snapshotYear;

    @Column(name = "snapshot_month", nullable = false)
    private Integer snapshotMonth;

    @Column(name = "total_assets", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAssets;

    @Column(name = "total_liabilities", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalLiabilities;

    @Column(name = "net_worth", nullable = false, precision = 18, scale = 2)
    private BigDecimal netWorth;

    /** JSON dạng {"CASH":"1000.00",...} - tổng giá trị theo từng loại tài sản. */
    @Column(name = "breakdown_json", columnDefinition = "TEXT")
    private String breakdownJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;
}
