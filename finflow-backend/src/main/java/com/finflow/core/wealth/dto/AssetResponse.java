package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetAllocationGroup;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.enums.LiquidityLevel;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

@Data
@Builder
public class AssetResponse {
    private UUID id;
    private String name;
    private AssetType assetType;
    private AssetAllocationGroup allocationGroup;
    private String institution;
    private String symbol;
    private BigDecimal quantity;
    private String unit;
    private BigDecimal unitPrice;
    private ZonedDateTime priceUpdatedAt;
    private BigDecimal costBasis;
    private BigDecimal currentValue;
    private BigDecimal profitLoss;
    private BigDecimal profitLossPercent;
    private BigDecimal annualInterestRate;
    private BigDecimal expectedReturnRate;
    private BigDecimal monthlyContribution;
    private LiquidityLevel liquidityLevel;
    private Integer termMonths;
    private LocalDate startDate;
    private LocalDate maturityDate;
    private Long daysToMaturity;
    private boolean autoRenew;
    private String notes;
    private boolean archived;
    private ZonedDateTime createdAt;
    private ZonedDateTime updatedAt;
}
