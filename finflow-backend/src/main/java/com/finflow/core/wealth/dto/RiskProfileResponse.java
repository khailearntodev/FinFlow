package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetAllocationGroup;
import com.finflow.core.wealth.enums.MascotProfileType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class RiskProfileResponse {
    private boolean configured;
    private int riskScore;
    private MascotProfileType mascotType;
    private String mascotName;
    private String profileLabel;
    private String description;
    private List<Integer> answers;
    private Map<AssetAllocationGroup, BigDecimal> targetAllocation;
    private Map<AssetAllocationGroup, BigDecimal> actualAllocation;
    private Map<AssetAllocationGroup, BigDecimal> drifts;
    private boolean rebalanceNeeded;
    private BigDecimal totalAssets;
    private BigDecimal suggestedMonthlyCash;
    private BigDecimal monthlyExpenseBaseline;
    private RebalancePlanResponse defaultRebalancePlan;
}
