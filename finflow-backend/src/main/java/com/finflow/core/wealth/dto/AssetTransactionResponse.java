package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetTransactionType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

@Data
@Builder
public class AssetTransactionResponse {
    private UUID id;
    private UUID assetId;
    private AssetTransactionType type;
    private BigDecimal amountDelta;
    private BigDecimal valueAfter;
    private LocalDate transactionDate;
    private String note;
    private ZonedDateTime createdAt;
}
