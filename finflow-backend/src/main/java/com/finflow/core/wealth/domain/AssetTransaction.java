package com.finflow.core.wealth.domain;

import com.finflow.core.wealth.enums.AssetTransactionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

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
@Table(name = "wealth_asset_transactions", indexes = {
        @Index(name = "idx_wealth_tx_asset", columnList = "asset_id"),
        @Index(name = "idx_wealth_tx_user", columnList = "user_id")
})
public class AssetTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "asset_id", nullable = false)
    private UUID assetId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private AssetTransactionType type;

    /** Biến động có dấu: nạp/lãi dương, rút âm, định giá lại = chênh lệch giá trị. */
    @Column(name = "amount_delta", nullable = false, precision = 18, scale = 2)
    private BigDecimal amountDelta;

    @Column(name = "value_after", nullable = false, precision = 18, scale = 2)
    private BigDecimal valueAfter;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(name = "note", length = 500)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;
}
