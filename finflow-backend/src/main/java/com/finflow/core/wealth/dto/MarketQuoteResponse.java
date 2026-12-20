package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.ZonedDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarketQuoteResponse {
    private String symbol;
    private AssetType assetType;
    private BigDecimal unitPriceVnd;
    private BigDecimal rawPrice;
    private String rawCurrency;
    private BigDecimal exchangeRateUsed;
    private String source;
    private ZonedDateTime fetchedAt;
}
