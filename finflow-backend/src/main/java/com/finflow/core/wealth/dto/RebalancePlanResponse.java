package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetAllocationGroup;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class RebalancePlanResponse {
    private BigDecimal newCash;
    private BigDecimal totalAfter;
    private List<RebalanceItem> items;

    @Data
    @Builder
    public static class RebalanceItem {
        private AssetAllocationGroup group;
        private String groupLabel;
        private BigDecimal currentValue;
        private BigDecimal currentPercent;
        private BigDecimal targetPercent;
        private BigDecimal driftPercent;
        private BigDecimal suggestedAmount;
        private BigDecimal projectedPercent;
    }
}
