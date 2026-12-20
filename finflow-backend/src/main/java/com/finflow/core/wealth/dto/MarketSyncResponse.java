package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarketSyncResponse {
    private int updatedCount;
    private int unchangedCount;
    private int failedCount;
    private ZonedDateTime syncedAt;
    private List<SyncItem> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SyncItem {
        private UUID assetId;
        private String name;
        private String symbol;
        private AssetType assetType;
        private String status;
        private BigDecimal previousValue;
        private BigDecimal newValue;
        private BigDecimal unitPriceVnd;
        private String source;
        private String message;
    }
}
