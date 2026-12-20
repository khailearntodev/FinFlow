package com.finflow.core.wealth.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class WealthOverviewResponse {
    private BigDecimal totalAssets;
    private BigDecimal totalCostBasis;
    private BigDecimal profitLoss;
    private BigDecimal profitLossPercent;
    private BigDecimal totalLiabilities;
    private BigDecimal netWorth;
    private BigDecimal debtToAssetRatio;
    private BigDecimal liquidAssets;
    private int assetCount;
    private List<AllocationSlice> byType;
    private List<AllocationSlice> byGroup;
    private List<NetWorthPoint> history;
    private List<AssetResponse> topAssets;
    private List<AssetResponse> upcomingMaturities;

    @Data
    @Builder
    public static class AllocationSlice {
        private String key;
        private BigDecimal value;
        private BigDecimal percent;
        private int count;
    }

    @Data
    @Builder
    public static class NetWorthPoint {
        private int year;
        private int month;
        private BigDecimal totalAssets;
        private BigDecimal totalLiabilities;
        private BigDecimal netWorth;
    }
}
